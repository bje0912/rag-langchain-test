import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'

import { useRagStore } from './ragStore'

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' }
  })
}

describe('RAG Pinia store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  test('기본 엔진은 langchain-python이다', () => {
    const store = useRagStore()

    expect(store.selectedEngine).toBe('langchain-python')
  })

  test('PDF 업로드 후 문서 목록과 상태 메시지를 갱신한다', async () => {
    const document = {
      id: 'doc-1',
      name: 'guide.pdf',
      kind: 'PDF',
      engine: 'spring-ai',
      status: 'REGISTERED',
      source: 'guide.pdf',
      message: 'PDF 문서가 등록되었습니다.',
      createdAt: '2026-08-07T00:00:00Z'
    }
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(jsonResponse(document))
      .mockResolvedValueOnce(jsonResponse([document]))
    vi.stubGlobal('fetch', fetchMock)

    const store = useRagStore()
    store.selectEngine('spring-ai')
    const file = new Blob(['pdf'], { type: 'application/pdf' }) as File

    await store.uploadPdf(file)

    expect(fetchMock.mock.calls[0][0]).toContain('/api/documents/pdf?engine=spring-ai')
    expect(store.documents).toHaveLength(1)
    expect(store.statusMessage).toBe('PDF 문서가 등록되었습니다.')
  })

  test('URL 등록 요청은 선택된 엔진을 JSON 본문에 포함한다', async () => {
    const document = {
      id: 'doc-2',
      name: 'https://example.com',
      kind: 'URL',
      engine: 'langchain-python',
      status: 'REGISTERED',
      source: 'https://example.com',
      message: 'URL이 등록되었습니다.',
      createdAt: '2026-08-07T00:00:00Z'
    }
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(jsonResponse(document))
      .mockResolvedValueOnce(jsonResponse([document]))
    vi.stubGlobal('fetch', fetchMock)

    const store = useRagStore()
    await store.ingestUrl('https://example.com')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/documents/url')
    expect(fetchMock.mock.calls[0][1]?.body).toBe(
      JSON.stringify({ url: 'https://example.com', engine: 'langchain-python' })
    )
    expect(store.documents[0].kind).toBe('URL')
  })

  test('질문 응답을 store에 저장한다', async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(
      jsonResponse({
        answer: 'stub answer',
        engine: 'spring-ai',
        sources: []
      })
    )
    vi.stubGlobal('fetch', fetchMock)

    const store = useRagStore()
    store.selectEngine('spring-ai')
    store.topK = 3

    await store.askQuestion('무엇을 설명하나요?')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/chat/ask')
    expect(fetchMock.mock.calls[0][1]?.body).toBe(
      JSON.stringify({ question: '무엇을 설명하나요?', engine: 'spring-ai', topK: 3 })
    )
    expect(store.answer?.answer).toBe('stub answer')
    expect(store.statusMessage).toBe('spring-ai 엔진 응답 완료')
  })
})
