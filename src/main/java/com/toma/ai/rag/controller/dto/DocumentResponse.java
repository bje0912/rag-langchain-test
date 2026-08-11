package com.toma.ai.rag.controller.dto;

import java.time.Instant;

import com.toma.ai.rag.model.DocumentKind;
import com.toma.ai.rag.model.DocumentStatus;
import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.service.dto.DocumentResult;

public record DocumentResponse(
		String id,
		String name,
		DocumentKind kind,
		RagEngine engine,
		DocumentStatus status,
		String source,
		String message,
		Instant createdAt
) {

	public static DocumentResponse from(DocumentResult document) {
		return new DocumentResponse(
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
