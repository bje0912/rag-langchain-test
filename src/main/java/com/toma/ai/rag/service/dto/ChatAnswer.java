package com.toma.ai.rag.service.dto;

import java.util.List;

import com.toma.ai.rag.model.RagEngine;

public record ChatAnswer(
		String answer,
		RagEngine engine,
		List<Source> sources
) {
}
