from __future__ import annotations

import re
from collections import OrderedDict
from dataclasses import dataclass
from typing import Protocol

import httpx
import psycopg
from langchain_core.documents import Document
from langchain_ollama import ChatOllama, OllamaEmbeddings
from langchain_postgres.vectorstores import PGVector
from langchain_text_splitters import RecursiveCharacterTextSplitter

from app.config import Settings
from app.rag.loaders import clean_web_text, load_pdf, load_url
from app.rag.prompt import ANSWER_PROMPT
from app.schemas import AnswerResponse, HealthResponse, IngestionResponse, SourceResponse

MAX_SOURCE_COUNT = 3
MAX_SOURCE_SNIPPET_LENGTH = 280


class VectorStore(Protocol):
    def add_documents(self, documents: list[Document], ids: list[str]) -> list[str] | None:
        ...

    def similarity_search(self, query: str, k: int) -> list[Document]:
        ...


class ChatModel(Protocol):
    def invoke(self, input: object) -> object:
        ...


@dataclass
class RagDependencies:
    vector_store: VectorStore | None = None
    chat_model: ChatModel | None = None


class RagService:
    def __init__(self, settings: Settings, dependencies: RagDependencies | None = None) -> None:
        self.settings = settings
        self.dependencies = dependencies or RagDependencies()
        self._vector_store: VectorStore | None = dependencies.vector_store if dependencies else None
        self._chat_model: ChatModel | None = dependencies.chat_model if dependencies else None
        self.splitter = RecursiveCharacterTextSplitter(
            chunk_size=settings.chunk_size,
            chunk_overlap=settings.chunk_overlap,
        )

    def ingest_pdf(self, content: bytes, filename: str, document_id: str | None = None) -> IngestionResponse:
        documents = load_pdf(content, filename, document_id)
        return self._index_documents(documents)

    def ingest_url(self, url: str, document_id: str | None = None) -> IngestionResponse:
        documents = load_url(url, document_id, self.settings.request_timeout_seconds)
        return self._index_documents(documents)

    def answer(self, question: str, top_k: int | None = None) -> AnswerResponse:
        resolved_top_k = top_k or self.settings.default_top_k
        documents = self.vector_store.similarity_search(question, k=resolved_top_k)

        if not documents:
            return AnswerResponse(
                answer="색인된 문서에서 질문에 답할 충분한 정보를 찾지 못했습니다.",
                sources=[],
            )

        context = self._format_context(documents)
        messages = ANSWER_PROMPT.format_messages(context=context, question=question)
        response = self.chat_model.invoke(messages)
        answer = getattr(response, "content", str(response))
        sources = self._sources_from_documents(documents, question, answer)

        return AnswerResponse(answer=answer, sources=sources)

    def health(self) -> HealthResponse:
        details: dict[str, str] = {}
        ollama_ready = self._check_ollama(details)
        database_ready = self._check_database(details)
        status = "UP" if ollama_ready and database_ready else "DOWN"
        return HealthResponse(
            status=status,
            ollamaReady=ollama_ready,
            databaseReady=database_ready,
            details=details,
        )

    @property
    def vector_store(self) -> VectorStore:
        if self._vector_store is None:
            embeddings = OllamaEmbeddings(
                model=self.settings.ollama_embedding_model,
                base_url=self.settings.ollama_base_url,
            )
            self._vector_store = PGVector(
                embeddings=embeddings,
                connection=self.settings.database_url,
                collection_name=self.settings.collection_name,
                use_jsonb=True,
                create_extension=True,
            )
        return self._vector_store

    @property
    def chat_model(self) -> ChatModel:
        if self._chat_model is None:
            self._chat_model = ChatOllama(
                model=self.settings.ollama_chat_model,
                base_url=self.settings.ollama_base_url,
                temperature=0,
            )
        return self._chat_model

    def _index_documents(self, documents: list[Document]) -> IngestionResponse:
        chunks = self.splitter.split_documents(documents)
        if not chunks:
            raise ValueError("문서에서 청크를 생성하지 못했습니다.")

        document_id = str(documents[0].metadata["document_id"])
        for chunk_index, chunk in enumerate(chunks):
            chunk.metadata["chunk_index"] = chunk_index

        ids = [f"{document_id}:{index}" for index in range(len(chunks))]
        self.vector_store.add_documents(chunks, ids=ids)

        metadata = documents[0].metadata
        kind = str(metadata["kind"])
        name = str(metadata["name"])
        source = str(metadata["source"])
        return IngestionResponse(
            id=document_id,
            name=name,
            kind=kind,
            status="INDEXED",
            source=source,
            message=f"{self._kind_label(kind)} 문서를 {len(chunks)}개의 청크로 인덱싱했습니다.",
            chunkCount=len(chunks),
        )

    def _format_context(self, documents: list[Document]) -> str:
        blocks = []
        for index, document in enumerate(documents, start=1):
            source = document.metadata.get("source", "unknown")
            page = document.metadata.get("page")
            page_label = f", page {page}" if page else ""
            blocks.append(f"[{index}] source: {source}{page_label}\n{document.page_content}")
        return "\n\n".join(blocks)

    def _sources_from_documents(self, documents: list[Document], question: str, answer: str) -> list[SourceResponse]:
        grouped_documents: OrderedDict[tuple[str, str, str], list[Document]] = OrderedDict()
        for document in documents:
            metadata = document.metadata
            kind = str(metadata.get("kind", ""))
            document_id = str(metadata.get("document_id", ""))
            source = str(metadata.get("source", ""))
            page = metadata.get("page")
            owner = "URL" if kind == "URL" else document_id
            key = (
                owner,
                source,
                "" if page is None else str(page),
            )
            grouped_documents.setdefault(key, []).append(document)

        keywords = self._keywords(f"{question} {answer}")
        sources = [
            self._source_from_document(self._best_source_document(group, keywords))
            for group in grouped_documents.values()
        ]
        return sources[:MAX_SOURCE_COUNT]

    def _best_source_document(self, documents: list[Document], keywords: set[str]) -> Document:
        return max(
            documents,
            key=lambda document: self._source_relevance_score(document.page_content, keywords),
        )

    def _source_relevance_score(self, content: str, keywords: set[str]) -> int:
        text = self._compact_source_content(content).lower()
        return sum(text.count(keyword.lower()) for keyword in keywords)

    def _source_from_document(self, document: Document) -> SourceResponse:
        metadata = document.metadata
        return SourceResponse(
            documentId=str(metadata.get("document_id", "")),
            source=str(metadata.get("source", "")),
            title=str(metadata.get("title") or metadata.get("name") or metadata.get("source", "")),
            page=metadata.get("page"),
            content=self._source_snippet(document.page_content),
        )

    def _source_snippet(self, content: str) -> str:
        text = self._compact_source_content(content)
        if len(text) <= MAX_SOURCE_SNIPPET_LENGTH:
            return text

        snippet = text[:MAX_SOURCE_SNIPPET_LENGTH].rstrip()
        boundary = max(snippet.rfind(". "), snippet.rfind("다. "), snippet.rfind("요. "), snippet.rfind(" "))
        if boundary >= 80:
            snippet = snippet[:boundary].rstrip()
        return f"{snippet}..."

    def _compact_source_content(self, content: str) -> str:
        cleaned = clean_web_text(content)
        return re.sub(r"\s+", " ", cleaned).strip()

    def _keywords(self, value: str) -> set[str]:
        candidates = re.findall(r"[0-9A-Za-z가-힣]{2,}", value.lower())
        stopwords = {
            "여기서",
            "설명하고",
            "있는",
            "찾아줘",
            "문서는",
            "무엇에",
            "대한",
            "내용이야",
            "출처",
            "source",
        }
        return {candidate for candidate in candidates if candidate not in stopwords}

    def _check_ollama(self, details: dict[str, str]) -> bool:
        try:
            response = httpx.get(
                f"{self.settings.ollama_base_url.rstrip('/')}/api/tags",
                timeout=self.settings.request_timeout_seconds,
            )
            response.raise_for_status()
            details["ollama"] = "정상"
            return True
        except Exception as exc:
            details["ollama"] = "실패: Ollama에 연결할 수 없습니다."
            return False

    def _check_database(self, details: dict[str, str]) -> bool:
        try:
            with psycopg.connect(self._psycopg_database_url(), connect_timeout=3) as connection:
                with connection.cursor() as cursor:
                    cursor.execute("SELECT 1")
                    cursor.fetchone()
            details["database"] = "정상"
            return True
        except Exception as exc:
            details["database"] = "실패: 데이터베이스에 연결할 수 없습니다."
            return False

    def _psycopg_database_url(self) -> str:
        return self.settings.database_url.replace("postgresql+psycopg://", "postgresql://", 1)

    def _kind_label(self, kind: str) -> str:
        return "PDF" if kind == "PDF" else "URL"
