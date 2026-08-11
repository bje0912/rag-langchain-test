package com.toma.ai.rag.model;

import java.time.Instant;

public record IndexedDocument(
		String id,
		String name,
		DocumentKind kind,
		RagEngine engine,
		DocumentStatus status,
		String source,
		String message,
		Instant createdAt
) {
}
