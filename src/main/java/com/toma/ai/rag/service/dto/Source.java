package com.toma.ai.rag.service.dto;

public record Source(
		String documentId,
		String source,
		String title,
		Integer page,
		String content
) {
}
