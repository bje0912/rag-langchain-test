from io import BytesIO
from threading import Thread
from http.server import BaseHTTPRequestHandler, HTTPServer

import pytest
from reportlab.pdfgen import canvas

from app.rag.loaders import load_pdf, load_url


def make_pdf(text: str) -> bytes:
    buffer = BytesIO()
    pdf = canvas.Canvas(buffer)
    pdf.drawString(72, 720, text)
    pdf.save()
    return buffer.getvalue()


def test_pdf_loader_extracts_text_and_metadata() -> None:
    documents = load_pdf(make_pdf("LangChain PDF sample"), "sample.pdf", "doc-1")

    assert len(documents) == 1
    assert "LangChain PDF sample" in documents[0].page_content
    assert documents[0].metadata["document_id"] == "doc-1"
    assert documents[0].metadata["page"] == 1


def test_pdf_loader_rejects_empty_file() -> None:
    with pytest.raises(ValueError, match="PDF 파일은 비어 있을 수 없습니다"):
        load_pdf(b"", "empty.pdf", "doc-1")


def test_url_loader_extracts_text_and_metadata() -> None:
    server = HtmlServer(
        """
        <html>
          <head><title>RAG Reference</title></head>
          <body>
            <nav>본문 바로가기</nav>
            <main>LOAD SPLIT EMBED STORE</main>
            <footer>Copyright Example. 무단 전재 및 재배포 금지.</footer>
          </body>
        </html>
        """
    )
    server.start()
    try:
        documents = load_url(server.url, "doc-url", 5)
    finally:
        server.stop()

    assert len(documents) == 1
    assert "LOAD SPLIT EMBED STORE" in documents[0].page_content
    assert "본문 바로가기" not in documents[0].page_content
    assert "무단 전재" not in documents[0].page_content
    assert documents[0].metadata["document_id"] == "doc-url"
    assert documents[0].metadata["source"] == server.url
    assert documents[0].metadata["name"] == "RAG Reference"
    assert documents[0].metadata["title"] == "RAG Reference"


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
