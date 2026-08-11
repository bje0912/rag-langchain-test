export type RagEngine = 'langchain-python' | 'spring-ai'
export type DocumentKind = 'PDF' | 'URL'
export type DocumentStatus = 'REGISTERED' | 'INDEXED' | 'FAILED'

export interface DocumentResponse {
  id: string
  name: string
  kind: DocumentKind
  engine: RagEngine
  status: DocumentStatus
  source: string
  message: string
  createdAt: string
}

export interface SourceResponse {
  documentId: string
  source: string
  title: string | null
  page: number | null
  content: string
}

export interface ChatAnswerResponse {
  answer: string
  engine: RagEngine
  sources: SourceResponse[]
}

export interface RagHealthResponse {
  ollamaReady: boolean
  databaseReady: boolean
  pythonReady: boolean
  springAiReady: boolean
  details: Record<string, string>
}

export interface ApiErrorResponse {
  timestamp: string
  status: number
  error: string
  message: string
  path: string
  details: string[]
}
