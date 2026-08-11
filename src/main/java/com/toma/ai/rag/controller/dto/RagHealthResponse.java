package com.toma.ai.rag.controller.dto;

import java.util.Map;

import com.toma.ai.rag.service.dto.RagHealth;

public record RagHealthResponse(
		boolean ollamaReady,
		boolean databaseReady,
		boolean pythonReady,
		boolean springAiReady,
		Map<String, String> details
) {

	public static RagHealthResponse from(RagHealth health) {
		return new RagHealthResponse(
				health.ollamaReady(),
				health.databaseReady(),
				health.pythonReady(),
				health.springAiReady(),
				health.details()
		);
	}
}
