import json
from json import JSONDecodeError
from typing import TypeVar

from fastapi import FastAPI, File, Form, HTTPException, Request, UploadFile
from pydantic import BaseModel, ValidationError

from app.config import get_settings
from app.rag.service import RagService
from app.schemas import (
    AnswerResponse,
    AskRequest,
    HealthResponse,
    IngestionResponse,
    UrlIngestionRequest,
)

RequestModel = TypeVar("RequestModel", bound=BaseModel)


def create_app(rag_service: RagService | None = None) -> FastAPI:
    settings = get_settings()
    service = rag_service or RagService(settings)
    app = FastAPI(title=settings.app_name)

    @app.get("/health", response_model=HealthResponse)
    def health() -> HealthResponse:
        return service.health()

    @app.post("/documents/pdf", response_model=IngestionResponse)
    async def ingest_pdf(
        file: UploadFile = File(...),
        document_id: str | None = Form(default=None, alias="documentId"),
    ) -> IngestionResponse:
        payload = await file.read()
        return service.ingest_pdf(
            content=payload,
            filename=file.filename or "uploaded.pdf",
            document_id=document_id,
        )

    @app.post("/documents/url", response_model=IngestionResponse)
    async def ingest_url(request: Request) -> IngestionResponse:
        payload = await read_json_body(request, UrlIngestionRequest)
        return service.ingest_url(str(payload.url), payload.document_id)

    @app.post("/chat/ask", response_model=AnswerResponse)
    async def ask(request: Request) -> AnswerResponse:
        payload = await read_json_body(request, AskRequest)
        return service.answer(payload.question, payload.top_k)

    return app


async def read_json_body(request: Request, model_type: type[RequestModel]) -> RequestModel:
    raw_body = await request.body()
    if not raw_body:
        raise HTTPException(status_code=400, detail="JSON 요청 본문이 비어 있습니다.")

    try:
        payload = json.loads(raw_body)
    except (JSONDecodeError, UnicodeDecodeError) as exc:
        raise HTTPException(status_code=400, detail="JSON 요청 본문을 해석하지 못했습니다.") from exc

    try:
        return model_type.model_validate(payload)
    except ValidationError as exc:
        raise HTTPException(status_code=422, detail="요청 값이 올바르지 않습니다.") from exc


app = create_app()
