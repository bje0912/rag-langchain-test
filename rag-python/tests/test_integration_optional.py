import os
from io import BytesIO
from http.server import BaseHTTPRequestHandler, HTTPServer
from threading import Thread
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient
from reportlab.pdfgen import canvas

from app.main import app


pytestmark = pytest.mark.skipif(
    os.getenv("RUN_RAG_INTEGRATION_TESTS") != "true",
    reason="Set RUN_RAG_INTEGRATION_TESTS=true when Ollama and pgvector are running.",
)


def make_pdf(text: str) -> bytes:
    buffer = BytesIO()
    pdf = canvas.Canvas(buffer)
    pdf.drawString(72, 720, text)
    pdf.save()
    return buffer.getvalue()


def test_pdf_ingestion_and_ollama_answer_with_live_infra() -> None:
    client = TestClient(app)
    document_id = f"integration-pdf-{uuid4()}"

    ingestion = client.post(
        "/documents/pdf",
        data={"documentId": document_id},
        files={"file": ("sample.pdf", make_pdf("RAG means retrieval augmented generation."), "application/pdf")},
    )
    answer = client.post("/chat/ask", json={"question": "What does RAG mean?", "topK": 2})

    assert ingestion.status_code == 200
    assert ingestion.json()["status"] == "INDEXED"
    assert answer.status_code == 200
    assert answer.json()["sources"]


def test_url_ingestion_and_ollama_answer_with_live_infra() -> None:
    server = HtmlServer("<html><head><title>RAG URL Sample</title></head><body>RAG stores chunks in pgvector.</body></html>")
    server.start()
    try:
        client = TestClient(app)
        document_id = f"integration-url-{uuid4()}"
        ingestion = client.post(
            "/documents/url",
            json={"documentId": document_id, "url": server.url},
        )
        answer = client.post("/chat/ask", json={"question": "Where are chunks stored?", "topK": 2})
    finally:
        server.stop()

    assert ingestion.status_code == 200
    assert ingestion.json()["status"] == "INDEXED"
    assert answer.status_code == 200
    assert answer.json()["sources"]


class HtmlServer:
    def __init__(self, html: str) -> None:
        self.html = html.encode()
        self.server = HTTPServer(("localhost", 0), self._handler())
        self.thread = Thread(target=self.server.serve_forever, daemon=True)
        self.url = f"http://localhost:{self.server.server_port}/reference"

    def start(self) -> None:
        self.thread.start()

    def stop(self) -> None:
        self.server.shutdown()
        self.thread.join(timeout=5)

    def _handler(self):
        html = self.html

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self) -> None:
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.end_headers()
                self.wfile.write(html)

            def log_message(self, format: str, *args: object) -> None:
                return

        return Handler
