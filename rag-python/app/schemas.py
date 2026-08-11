from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, HttpUrl

DocumentKind = Literal["PDF", "URL"]
DocumentStatus = Literal["INDEXED", "FAILED"]


class UrlIngestionRequest(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    url: HttpUrl
    document_id: str | None = Field(default=None, alias="documentId")


class IngestionResponse(BaseModel):
    id: str
    name: str
    kind: DocumentKind
    engine: Literal["langchain-python"] = "langchain-python"
    status: DocumentStatus
    source: str
    message: str
    chunk_count: int = Field(alias="chunkCount")


class AskRequest(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    question: str = Field(min_length=1)
    top_k: int = Field(default=5, alias="topK", ge=1, le=20)


class SourceResponse(BaseModel):
    document_id: str = Field(alias="documentId")
    source: str
    title: str | None = None
    page: int | None = None
    content: str


class AnswerResponse(BaseModel):
    answer: str
    engine: Literal["langchain-python"] = "langchain-python"
    sources: list[SourceResponse]


class HealthResponse(BaseModel):
    status: Literal["UP", "DOWN"]
    ollama_ready: bool = Field(alias="ollamaReady")
    database_ready: bool = Field(alias="databaseReady")
    details: dict[str, str]
