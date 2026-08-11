package com.toma.ai.rag.service.dto;

import java.time.Instant;

import com.toma.ai.rag.model.DocumentKind;
import com.toma.ai.rag.model.DocumentStatus;
import com.toma.ai.rag.model.IndexedDocument;
import com.toma.ai.rag.model.RagEngine;

public record DocumentResult(
		String id,
		String name,
		DocumentKind kind,
		RagEngine engine,
		DocumentStatus status,
		String source,
		String message,
		Instant createdAt
) {

	public static DocumentResult from(IndexedDocument document) {
		return new DocumentResult(
				document.id(),
				document.name(),
				document.kind(),
				document.engine(),
				document.status(),
				document.source(),
				document.message(),
				document.createdAt()
		);
	}
}
