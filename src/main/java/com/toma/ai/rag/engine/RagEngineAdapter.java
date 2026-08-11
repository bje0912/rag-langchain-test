package com.toma.ai.rag.engine;

import org.springframework.web.multipart.MultipartFile;

import com.toma.ai.rag.model.DocumentKind;
import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.service.dto.ChatAnswer;
import com.toma.ai.rag.service.dto.IngestionResult;

public interface RagEngineAdapter {

	RagEngine engine();

	IngestionResult ingestPdf(String documentId, String filename, MultipartFile file);

	IngestionResult ingestUrl(String documentId, String url);

	default String deferredMessage(DocumentKind kind, String step) {
		return kind + " 문서가 등록되었습니다. 실제 인덱싱은 " + step + "에서 구현됩니다.";
	}

	ChatAnswer ask(String question, int topK);
}
