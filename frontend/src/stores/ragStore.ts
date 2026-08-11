import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import {
  askQuestion as askQuestionApi,
  fetchDocuments,
  fetchHealth,
  ingestUrl as ingestUrlApi,
  uploadPdf as uploadPdfApi
} from '../services/ragApi'
import type { ChatAnswerResponse, DocumentResponse, RagEngine, RagHealthResponse } from '../types'

export const useRagStore = defineStore('rag', () => {
  const selectedEngine = ref<RagEngine>('langchain-python')
  const topK = ref(5)
  const documents = ref<DocumentResponse[]>([])
  const answer = ref<ChatAnswerResponse | null>(null)
  const health = ref<RagHealthResponse | null>(null)
  const statusMessage = ref('대기 중')
  const errorMessage = ref('')
  const isIndexing = ref(false)
  const isAsking = ref(false)
  const isCheckingHealth = ref(false)

  const hasDocuments = computed(() => documents.value.length > 0)
  const isBusy = computed(() => isIndexing.value || isAsking.value || isCheckingHealth.value)

  function selectEngine(engine: RagEngine) {
    selectedEngine.value = engine
  }

  async function refreshDocuments() {
    documents.value = await fetchDocuments()
  }

  async function uploadPdf(file: File) {
    statusMessage.value = 'PDF 인덱싱 중'
    return runIndexing(async () => {
      const document = await uploadPdfApi(file, selectedEngine.value)
      await refreshDocuments()
      statusMessage.value = document.message
      return document
    })
  }

  async function ingestUrl(url: string) {
    statusMessage.value = 'URL 인덱싱 중'
    return runIndexing(async () => {
      const document = await ingestUrlApi(url, selectedEngine.value)
      await refreshDocuments()
      statusMessage.value = document.message
      return document
    })
  }

  async function askQuestion(question: string) {
    isAsking.value = true
    errorMessage.value = ''
    statusMessage.value = '답변 생성 중'
    try {
      answer.value = await askQuestionApi(question, selectedEngine.value, topK.value)
      statusMessage.value = `${answer.value.engine} 엔진 응답 완료`
      return answer.value
    }
    catch (error) {
      errorMessage.value = messageFrom(error)
      throw error
    }
    finally {
      isAsking.value = false
    }
  }

  async function checkHealth() {
    isCheckingHealth.value = true
    errorMessage.value = ''
    statusMessage.value = '상태 확인 중'
    try {
      health.value = await fetchHealth()
      statusMessage.value = '상태 확인 완료'
      return health.value
    }
    catch (error) {
      errorMessage.value = messageFrom(error)
      throw error
    }
    finally {
      isCheckingHealth.value = false
    }
  }

  async function runIndexing<T>(operation: () => Promise<T>) {
    isIndexing.value = true
    errorMessage.value = ''
    try {
      return await operation()
    }
    catch (error) {
      errorMessage.value = messageFrom(error)
      throw error
    }
    finally {
      isIndexing.value = false
    }
  }

  function messageFrom(error: unknown) {
    return error instanceof Error ? error.message : '알 수 없는 오류가 발생했습니다.'
  }

  return {
    selectedEngine,
    topK,
    documents,
    answer,
    health,
    statusMessage,
    errorMessage,
    isIndexing,
    isAsking,
    isCheckingHealth,
    hasDocuments,
    isBusy,
    selectEngine,
    refreshDocuments,
    uploadPdf,
    ingestUrl,
    askQuestion,
    checkHealth
  }
})
