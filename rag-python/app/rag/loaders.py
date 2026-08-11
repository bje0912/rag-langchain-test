from __future__ import annotations

import re
from io import BytesIO
from uuid import uuid4

import httpx
from bs4 import BeautifulSoup
from langchain_core.documents import Document
from pypdf import PdfReader


def load_pdf(content: bytes, filename: str, document_id: str | None = None) -> list[Document]:
    if not content:
        raise ValueError("PDF 파일은 비어 있을 수 없습니다.")

    resolved_document_id = document_id or str(uuid4())
    reader = PdfReader(BytesIO(content))
    documents: list[Document] = []

    for page_index, page in enumerate(reader.pages, start=1):
        text = normalize_text(page.extract_text() or "")
        if not text:
            continue
        documents.append(
            Document(
                page_content=text,
                metadata={
                    "document_id": resolved_document_id,
                    "source": filename,
                    "name": filename,
                    "kind": "PDF",
                    "page": page_index,
                },
            )
        )

    if not documents:
        raise ValueError("PDF에서 추출 가능한 텍스트를 찾지 못했습니다.")

    return documents


def load_url(url: str, document_id: str | None = None, timeout_seconds: float = 15.0) -> list[Document]:
    resolved_document_id = document_id or str(uuid4())
    try:
        with httpx.Client(timeout=timeout_seconds, follow_redirects=True) as client:
            response = client.get(url)
            response.raise_for_status()
    except httpx.HTTPStatusError as exc:
        raise ValueError(f"URL 요청에 실패했습니다. 상태 코드: {exc.response.status_code}") from exc
    except httpx.RequestError as exc:
        raise ValueError("URL에 접근할 수 없습니다.") from exc

    soup = BeautifulSoup(response.text, "html.parser")
    for tag in soup(["script", "style", "noscript", "svg"]):
        tag.decompose()

    title = normalize_text(soup.title.string if soup.title and soup.title.string else url)
    text = clean_web_text(soup.get_text(separator="\n"))
    if not text:
        raise ValueError("URL에서 읽을 수 있는 텍스트를 찾지 못했습니다.")

    return [
        Document(
            page_content=text,
            metadata={
                "document_id": resolved_document_id,
                "source": url,
                "name": title,
                "title": title,
                "kind": "URL",
                "page": None,
            },
        )
    ]


def normalize_text(value: str) -> str:
    lines = [line.strip() for line in value.splitlines()]
    compacted = "\n".join(line for line in lines if line)
    return re.sub(r"[ \t]+", " ", compacted).strip()


def clean_web_text(value: str) -> str:
    lines = [line.strip() for line in normalize_text(value).splitlines()]
    cleaned: list[str] = []
    seen_consecutive: str | None = None

    for line in lines:
        if is_boilerplate_line(line):
            continue
        if line == seen_consecutive:
            continue
        cleaned.append(line)
        seen_consecutive = line

    return "\n".join(cleaned).strip()


def is_boilerplate_line(line: str) -> bool:
    if len(line) <= 1:
        return True

    exact_noise = {
        "본문 바로가기",
        "NAVER",
        "스포츠",
        "뉴스",
        "엔터",
        "메뉴",
        "홈",
        "야구",
        "해외야구",
        "축구",
        "해외축구",
        "농구",
        "배구",
        "N골프",
        "일반",
        "e스포츠",
        "아웃도어",
        "NEW",
        "영상",
        "일정",
        "순위",
        "포토",
        "홈 바로가기",
        "콘텐츠",
        "오늘의 경기",
        "승부예측",
        "연재",
        "이슈톡",
        "대학스포츠",
        "랭킹",
        "기타",
        "고객센터",
        "공식 블로그",
        "메뉴 닫기",
        "기사원문",
        "공감",
        "좋아요",
        "슬퍼요",
        "화나요",
        "팬이에요",
        "후속기사 원해요",
        "텍스트 음성 변환 서비스",
        "글자 크기 변경",
        "공유하기",
        "기자",
        "구독",
        "응원",
        "TALK",
        "언론사홈 바로가기",
        "Copyright",
        "닫기",
        "주요뉴스",
    }
    if line in exact_noise:
        return True

    noise_patterns = [
        r"^Copyright\s",
        r"^ⓒ",
        r"^©",
        r"무단 전재",
        r"재배포 금지",
        r"오분류",
        r"기사 섹션 분류",
        r"본문의 검색 링크",
        r"해당 언론사에서 선정",
        r"^▶",
        r"^\d+$",
    ]
    return any(re.search(pattern, line) for pattern in noise_patterns)
