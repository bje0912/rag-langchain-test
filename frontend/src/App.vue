<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { useRagStore } from './stores/ragStore'
import type { RagEngine, SourceResponse } from './types'

const store = useRagStore()
const url = ref('')
const question = ref('')
const fileInput = ref<HTMLInputElement | null>(null)
const isDragging = ref(false)

const engines: Array<{ value: RagEngine; label: string }> = [
  { value: 'langchain-python', label: 'LangChain Python' },
  { value: 'spring-ai', label: 'Spring AI' }
]

const canSubmitUrl = computed(() => url.value.trim().length > 0 && !store.isIndexing)
const canAsk = computed(() => question.value.trim().length > 0 && !store.isAsking)

onMounted(() => {
  void store.checkHealth().catch(() => undefined)
  void store.refreshDocuments().catch(() => undefined)
})

async function handleFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) {
    await store.uploadPdf(file)
  }
  input.value = ''
}

async function handleDrop(event: DragEvent) {
  isDragging.value = false
  const file = event.dataTransfer?.files?.[0]
  if (file) {
    await store.uploadPdf(file)
  }
}

async function submitUrl() {
  if (!canSubmitUrl.value) {
    return
  }
  await store.ingestUrl(url.value.trim())
  url.value = ''
}

async function submitQuestion() {
  if (!canAsk.value) {
    return
  }
  await store.askQuestion(question.value.trim())
}

function sourceTitle(source: SourceResponse) {
  return source.title?.trim() || source.source
}

function sourceHref(source: SourceResponse) {
  try {
    const parsedUrl = new URL(source.source)
    return parsedUrl.protocol === 'http:' || parsedUrl.protocol === 'https:' ? parsedUrl.toString() : ''
  }
  catch {
    return ''
  }
}

function sourceMeta(source: SourceResponse) {
  const parts: string[] = []
  const href = sourceHref(source)
  if (href) {
    parts.push(new URL(href).hostname)
  }
  if (source.page) {
    parts.push(`p. ${source.page}`)
  }
  return parts.join(' · ')
}
</script>

<template>
  <div class="app-shell">
    <header class="topbar">
      <div>
        <p class="eyebrow">RAG Study Workspace</p>
        <h1>PDF / URL Q&amp;A</h1>
      </div>
      <div class="topbar-actions">
        <div class="engine-toggle" aria-label="RAG 엔진 선택">
          <button
            v-for="engine in engines"
            :key="engine.value"
            type="button"
            :class="{ active: store.selectedEngine === engine.value }"
            @click="store.selectEngine(engine.value)"
          >
            {{ engine.label }}
          </button>
        </div>
        <button class="icon-button" type="button" title="상태 확인" @click="store.checkHealth">
          <span aria-hidden="true">↻</span>
        </button>
      </div>
    </header>

    <main class="workspace">
      <section class="panel ingestion-panel" aria-labelledby="ingestion-title" :aria-busy="store.isIndexing">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">LOAD / SPLIT / EMBED / STORE</p>
            <h2 id="ingestion-title">문서 등록</h2>
          </div>
          <span class="status-pill">{{ store.statusMessage }}</span>
        </div>

        <div v-if="store.isIndexing" class="progress-block" role="status" aria-live="polite">
          <div class="progress-row">
            <span>문서 처리 중</span>
            <small>LOAD / SPLIT / EMBED / STORE</small>
          </div>
          <div class="linear-progress" role="progressbar" aria-label="문서 처리 진행 중">
            <span />
          </div>
        </div>

        <div
          class="dropzone"
          :class="{ dragging: isDragging }"
          @dragover.prevent="isDragging = true"
          @dragleave="isDragging = false"
          @drop.prevent="handleDrop"
        >
          <input
            ref="fileInput"
            class="sr-only"
            type="file"
            accept="application/pdf,.pdf"
            @change="handleFileChange"
          />
          <button class="upload-symbol" type="button" title="PDF 선택" @click="fileInput?.click()">
            <span aria-hidden="true">↑</span>
          </button>
          <strong>PDF 파일</strong>
          <span>Drop File Here / Click to Upload</span>
        </div>

        <form class="url-form" @submit.prevent="submitUrl">
          <label for="url-input">URL</label>
          <div class="input-row">
            <input
              id="url-input"
              v-model="url"
              type="url"
              placeholder="https://example.com/reference"
            />
            <button type="submit" :disabled="!canSubmitUrl">
              <span aria-hidden="true">＋</span>
              등록
            </button>
          </div>
        </form>

        <div class="document-list">
          <div class="section-title">
            <h3>문서 목록</h3>
            <span>{{ store.documents.length }}</span>
          </div>
          <p v-if="!store.hasDocuments" class="empty-state">등록된 문서가 없습니다.</p>
          <ul v-else>
            <li v-for="document in store.documents" :key="document.id">
              <span class="doc-kind">{{ document.kind }}</span>
              <div>
                <strong>{{ document.name }}</strong>
                <small>{{ document.engine }} · {{ document.status }}</small>
              </div>
            </li>
          </ul>
        </div>
      </section>

      <section class="panel answer-panel" aria-labelledby="answer-title" :aria-busy="store.isAsking">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">RETRIEVE / ANSWER</p>
            <h2 id="answer-title">질문 응답</h2>
          </div>
          <label class="topk-control">
            topK
            <input v-model.number="store.topK" type="number" min="1" max="20" />
          </label>
        </div>

        <div v-if="store.isAsking" class="progress-block" role="status" aria-live="polite">
          <div class="progress-row">
            <span>답변 생성 중</span>
            <small>RETRIEVE / ANSWER</small>
          </div>
          <div class="linear-progress" role="progressbar" aria-label="답변 생성 진행 중">
            <span />
          </div>
        </div>

        <form class="question-form" @submit.prevent="submitQuestion">
          <label for="question-input">질문</label>
          <textarea
            id="question-input"
            v-model="question"
            rows="6"
            placeholder="문서에 대해 궁금한 내용을 입력하세요."
          />
          <button class="wide-button" type="submit" :disabled="!canAsk">
            <span aria-hidden="true">→</span>
            답변 받기
          </button>
        </form>

        <div class="answer-box">
          <div class="section-title">
            <h3>AI 답변</h3>
            <span v-if="store.answer">{{ store.answer.engine }}</span>
          </div>
          <p v-if="!store.answer" class="empty-state">아직 답변이 없습니다.</p>
          <p v-else>{{ store.answer.answer }}</p>
        </div>

        <div class="source-list">
          <div class="section-title">
            <h3>출처</h3>
            <span>{{ store.answer?.sources.length ?? 0 }}</span>
          </div>
          <p v-if="!store.answer?.sources.length" class="empty-state">표시할 출처가 없습니다.</p>
          <ul v-else>
            <li
              v-for="(source, index) in store.answer.sources"
              :key="`${source.documentId}-${source.page ?? 'url'}-${index}`"
            >
              <div class="source-heading">
                <a
                  v-if="sourceHref(source)"
                  :href="sourceHref(source)"
                  target="_blank"
                  rel="noreferrer"
                >
                  {{ sourceTitle(source) }}
                </a>
                <strong v-else>{{ sourceTitle(source) }}</strong>
                <small v-if="sourceMeta(source)">{{ sourceMeta(source) }}</small>
              </div>
              <p>{{ source.content }}</p>
            </li>
          </ul>
        </div>
      </section>
    </main>

    <aside class="health-strip" aria-label="RAG 상태">
      <span :class="{ ready: store.health?.ollamaReady }">Ollama</span>
      <span :class="{ ready: store.health?.databaseReady }">pgvector</span>
      <span :class="{ ready: store.health?.pythonReady }">Python</span>
      <span :class="{ ready: store.health?.springAiReady }">Spring AI</span>
    </aside>

    <p v-if="store.errorMessage" class="toast" role="alert">{{ store.errorMessage }}</p>
  </div>
</template>
