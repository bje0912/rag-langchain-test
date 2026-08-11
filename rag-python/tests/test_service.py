from langchain_core.documents import Document

from app.config import Settings
from app.rag.service import RagDependencies, RagService


class FakeVectorStore:
    def __init__(self) -> None:
        self.documents: list[Document] = []
        self.ids: list[str] = []

    def add_documents(self, documents: list[Document], ids: list[str]) -> list[str]:
        self.documents.extend(documents)
        self.ids.extend(ids)
        return ids

    def similarity_search(self, query: str, k: int) -> list[Document]:
        return self.documents[:k]


class FakeChatModel:
    def __init__(self, content: str = "stub answer from context") -> None:
        self.content = content

    def invoke(self, input: object) -> object:
        return type("FakeMessage", (), {"content": self.content})()


def test_service_indexes_url_documents_from_loader(monkeypatch) -> None:
    vector_store = FakeVectorStore()
    service = RagService(
        Settings(chunk_size=100, chunk_overlap=0),
        RagDependencies(vector_store=vector_store, chat_model=FakeChatModel()),
    )

    def fake_load_url(url: str, document_id: str | None, timeout_seconds: float) -> list[Document]:
        return [
            Document(
                page_content="LangChain uses loaders splitters embeddings and vector stores.",
                metadata={
                    "document_id": document_id,
                    "source": url,
                    "name": "Example",
                    "kind": "URL",
                    "page": None,
                },
            )
        ]

    monkeypatch.setattr("app.rag.service.load_url", fake_load_url)

    response = service.ingest_url("https://example.com", "doc-url")

    assert response.id == "doc-url"
    assert response.kind == "URL"
    assert response.status == "INDEXED"
    assert response.message == "URL 문서를 1개의 청크로 인덱싱했습니다."
    assert response.chunk_count >= 1
    assert vector_store.ids[0].startswith("doc-url:")


def test_service_answers_with_sources() -> None:
    vector_store = FakeVectorStore()
    vector_store.add_documents(
        [
            Document(
                page_content="The answer is in this chunk.",
                metadata={"document_id": "doc-1", "source": "sample.pdf", "name": "sample.pdf", "page": 2},
            )
        ],
        ids=["doc-1:0"],
    )
    service = RagService(
        Settings(),
        RagDependencies(vector_store=vector_store, chat_model=FakeChatModel()),
    )

    response = service.answer("Where is the answer?", 1)

    assert response.answer == "stub answer from context"
    assert response.sources[0].document_id == "doc-1"
    assert response.sources[0].title == "sample.pdf"
    assert response.sources[0].page == 2


def test_service_deduplicates_sources_and_prefers_relevant_snippet() -> None:
    vector_store = FakeVectorStore()
    vector_store.add_documents(
        [
            Document(
                page_content="주요뉴스\n해당 언론사에서 선정하며 언론사 페이지로 이동합니다.\n추천 기사 목록입니다.",
                metadata={
                    "document_id": "doc-1",
                    "source": "https://example.com/article",
                    "title": "양민혁 임대 기사",
                    "page": None,
                },
            ),
            Document(
                page_content="양민혁은 토트넘 협력 구단 베스테를로로 임대되어 경기 경험을 쌓는다.",
                metadata={
                    "document_id": "doc-1",
                    "source": "https://example.com/article",
                    "title": "양민혁 임대 기사",
                    "page": None,
                },
            ),
        ],
        ids=["doc-1:0", "doc-1:1"],
    )
    service = RagService(
        Settings(),
        RagDependencies(vector_store=vector_store, chat_model=FakeChatModel("양민혁")),
    )

    response = service.answer("한국인 선수 이름 찾아줘", 2)

    assert len(response.sources) == 1
    assert response.sources[0].title == "양민혁 임대 기사"
    assert response.sources[0].content == "양민혁은 토트넘 협력 구단 베스테를로로 임대되어 경기 경험을 쌓는다."
