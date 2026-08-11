package com.toma.ai.rag.controller.dto;

import com.toma.ai.rag.service.dto.Source;

public record SourceResponse(
		String documentId,
		String source,
		String title,
		Integer page,
		String content
) {

	public static SourceResponse from(Source source) {
		return new SourceResponse(
				source.documentId(),
				source.source(),
				source.title(),
				source.page(),
				source.content()
		);
	}
}
