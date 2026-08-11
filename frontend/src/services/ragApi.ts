import type {
  ApiErrorResponse,
  ChatAnswerResponse,
  DocumentResponse,
  RagEngine,
  RagHealthResponse
} from '../types'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, init)
  const payload = await parseJson(response)

  if (!response.ok) {
    throw new Error(formatApiError(payload))
  }

  return payload as T
}

async function parseJson(response: Response): Promise<unknown> {
  const text = await response.text()
  if (!text) {
    return null
  }
  return JSON.parse(text)
}

function formatApiError(payload: unknown): string {
  const error = payload as Partial<ApiErrorResponse> | null
  if (!error) {
    return '요청 처리 중 오류가 발생했습니다.'
  }
  const details = error.details?.length ? ` (${error.details.join(', ')})` : ''
  return `${error.message ?? error.error ?? '요청 처리 중 오류가 발생했습니다.'}${details}`
}

export async function uploadPdf(file: File, engine: RagEngine): Promise<DocumentResponse> {
  const formData = new FormData()
  formData.append('file', file)

  const searchParams = new URLSearchParams({ engine })
  return request<DocumentResponse>(`/api/documents/pdf?${searchParams.toString()}`, {
    method: 'POST',
    body: formData
  })
}

export async function ingestUrl(url: string, engine: RagEngine): Promise<DocumentResponse> {
  return request<DocumentResponse>('/api/documents/url', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ url, engine })
  })
}

export async function fetchDocuments(): Promise<DocumentResponse[]> {
  return request<DocumentResponse[]>('/api/documents')
}

export async function askQuestion(
  question: string,
  engine: RagEngine,
  topK: number
): Promise<ChatAnswerResponse> {
  return request<ChatAnswerResponse>('/api/chat/ask', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ question, engine, topK })
  })
}

export async function fetchHealth(): Promise<RagHealthResponse> {
  return request<RagHealthResponse>('/api/rag/health')
}
