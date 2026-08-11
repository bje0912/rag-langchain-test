from fastapi.testclient import TestClient
from langchain_core.documents import Document

from app.config import Settings
from app.main import create_app
from app.rag.service import RagDependencies, RagService


class FakeVectorStore:
    def __init__(self) -> None:
        self.documents: list[Document] = []

    def add_documents(self, documents: list[Document], ids: list[str]) -> list[str]:
        self.documents.extend(documents)
        return ids

    def similarity_search(self, query: str, k: int) -> list[Document]:
        return self.documents[:k]


class FakeChatModel:
    def invoke(self, input: object) -> object:
        return type("FakeMessage", (), {"content": "api answer"})()


def test_health_returns_common_shape(monkeypatch) -> None:
    service = RagService(
        Settings(),
        RagDependencies(vector_store=FakeVectorStore(), chat_model=FakeChatModel()),
    )
    monkeypatch.setattr(service, "_check_ollama", lambda details: details.update({"ollama": "정상"}) or True)
    monkeypatch.setattr(service, "_check_database", lambda details: details.update({"database": "정상"}) or True)
    client = TestClient(create_app(service))

    response = client.get("/health")

    assert response.status_code == 200
    assert response.json()["status"] == "UP"
    assert response.json()["ollamaReady"] is True
    assert response.json()["databaseReady"] is True


def test_url_ingestion_and_ask_flow(monkeypatch) -> None:
    service = RagService(
        Settings(chunk_size=100, chunk_overlap=0),
        RagDependencies(vector_store=FakeVectorStore(), chat_model=FakeChatModel()),
    )

    def fake_load_url(url: str, document_id: str | None, timeout_seconds: float) -> list[Document]:
        return [
            Document(
                page_content="RAG has load split embed store retrieve answer steps.",
                metadata={
                    "document_id": document_id,
                    "source": url,
                    "name": "Reference",
                    "kind": "URL",
                    "page": None,
                },
            )
        ]

    monkeypatch.setattr("app.rag.service.load_url", fake_load_url)
    client = TestClient(create_app(service))

    ingestion = client.post(
        "/documents/url",
        json={"documentId": "doc-api", "url": "https://example.com/reference"},
    )
    answer = client.post("/chat/ask", json={"question": "What are the steps?", "topK": 1})

    assert ingestion.status_code == 200
    assert ingestion.json()["id"] == "doc-api"
    assert ingestion.json()["chunkCount"] == 1
    assert answer.status_code == 200
    assert answer.json()["answer"] == "api answer"
    assert answer.json()["sources"][0]["documentId"] == "doc-api"
