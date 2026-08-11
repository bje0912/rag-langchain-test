package com.toma.ai.rag.controller.dto;

import com.toma.ai.rag.model.RagEngine;

import jakarta.validation.constraints.NotBlank;

public record UrlIngestionRequest(
		@NotBlank(message = "URL은 비어 있을 수 없습니다.")
		String url,

		RagEngine engine
) {
}
