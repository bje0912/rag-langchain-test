package com.toma.ai.rag.engine;

import java.util.List;

import org.springframework.stereotype.Component;

import com.toma.ai.rag.model.DocumentKind;
import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.service.dto.ChatAnswer;
import com.toma.ai.rag.service.dto.IngestionResult;

import org.springframework.web.multipart.MultipartFile;

@Component
public class SpringAiRagEngineAdapter implements RagEngineAdapter {

	@Override
	public RagEngine engine() {
		return RagEngine.SPRING_AI;
	}

	@Override
	public IngestionResult ingestPdf(String documentId, String filename, MultipartFile file) {
		return IngestionResult.registered(deferredMessage(DocumentKind.PDF, "Step 6"));
	}

	@Override
	public IngestionResult ingestUrl(String documentId, String url) {
		return IngestionResult.registered(deferredMessage(DocumentKind.URL, "Step 6"));
	}

	@Override
	public ChatAnswer ask(String question, int topK) {
		String answer = """
				Spring AI 엔진의 실제 RAG 답변 생성은 Step 6에서 구현됩니다. \
				현재 Step 3에서는 공통 API 계약, 요청 검증, 엔진 라우팅만 확인합니다. \
				요청 질문: %s, topK: %d
				""".formatted(question, topK).strip();
		return new ChatAnswer(answer, engine(), List.of());
	}
}
