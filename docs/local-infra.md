# 로컬 인프라 구성

이 문서는 Step 2의 로컬 인프라 실행 순서를 정리한다.

## 구성 요소

- PostgreSQL + pgvector: Docker Compose로 실행한다.
- Ollama: 로컬 PC에 설치한 Ollama 서비스를 사용한다.
- 로컬 기본 chat 모델: `qwen3:4b`
- 품질 비교용 chat 모델 후보: `qwen3:8b`
- 기본 embedding 모델: `bge-m3`

## 환경변수 준비

```powershell
Copy-Item .env.example .env
```

`.env`는 로컬 설정 파일이며 Git에 올리지 않는다. 기본값은 스터디용 로컬 값이다.

## PostgreSQL + pgvector 실행

```powershell
docker compose up -d postgres
```

상태 확인:

```powershell
docker compose ps
```

pgvector extension 확인:

```powershell
docker compose exec postgres psql -U rag -d rag -c "SELECT extversion FROM pg_extension WHERE extname = 'vector';"
```

중지:

```powershell
docker compose down
```

데이터까지 삭제:

```powershell
docker compose down -v
```

## Ollama 준비

Ollama가 설치되어 있고 실행 중인지 확인한다.

```powershell
ollama --version
Invoke-RestMethod http://localhost:11434/api/tags
```

Windows에서 `ollama` 명령이 바로 인식되지 않으면 새 터미널을 열거나 설치 경로의 실행 파일을 직접 호출한다.

```powershell
& "$env:LOCALAPPDATA\Programs\Ollama\ollama.exe" --version
& "$env:LOCALAPPDATA\Programs\Ollama\ollama.exe" list
```

모델 다운로드는 RAG 실행 직전에 진행한다. Step 2에서는 Ollama 설치, 실행, API 접근만 확인하면 충분하다.

최소 실행 모델:

- `qwen3:4b`: 로컬 기본 chat model
- `bge-m3`: embedding model

품질 비교용 추가 모델:

- `qwen3:8b`: 고사양 chat model 후보

필요한 시점에 모델을 내려받는다.

```powershell
ollama pull qwen3:4b
ollama pull bge-m3
# 품질 비교가 필요할 때만 실행
ollama pull qwen3:8b
```

모델 목록 확인:

```powershell
Invoke-RestMethod http://localhost:11434/api/tags
```

## Step 2 완료 기준

- `docker compose up -d postgres`가 성공한다.
- `pg_extension` 조회에서 `vector`가 확인된다.
- Ollama `/api/tags`가 응답한다.
- 모델 pull은 Step 5 또는 Step 6에서 실제 RAG 실행 전 수행한다.
