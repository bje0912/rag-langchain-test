package com.toma.ai.rag.service.dto;

import java.util.Map;

public record RagHealth(
		boolean ollamaReady,
		boolean databaseReady,
		boolean pythonReady,
		boolean springAiReady,
		Map<String, String> details
) {
}
