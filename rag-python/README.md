# Python FastAPI + LangChain RAG

Spring Boot 게이트웨이의 `langchain-python` 엔진이 호출하는 Python RAG 서버입니다.

## 실행

```powershell
cd C:\Users\baejaeeon\Desktop\source-code\rag-langchain-test\rag-python
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8001
```

## 기본 환경변수

```powershell
$env:RAG_OLLAMA_BASE_URL="http://localhost:11434"
$env:RAG_OLLAMA_CHAT_MODEL="qwen3:4b"
$env:RAG_OLLAMA_EMBEDDING_MODEL="bge-m3"
$env:RAG_DATABASE_URL="postgresql+psycopg://rag:rag@localhost:5432/rag"
```

코드 기본값은 로컬 검증이 쉬운 `qwen3:4b`입니다. 품질 비교가 필요하면 `RAG_OLLAMA_CHAT_MODEL`을 `qwen3:8b`로 override합니다.

## 테스트

```powershell
pytest
```

실제 Ollama와 pgvector까지 사용하는 통합 테스트는 다음 환경변수를 켠 뒤 실행합니다.

```powershell
$env:RUN_RAG_INTEGRATION_TESTS="true"
$env:RAG_OLLAMA_CHAT_MODEL="qwen3:4b"
pytest
```
