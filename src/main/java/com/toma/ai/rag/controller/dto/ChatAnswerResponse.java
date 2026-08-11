package com.toma.ai.rag.controller.dto;

import java.util.List;

import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.service.dto.ChatAnswer;

public record ChatAnswerResponse(
		String answer,
		RagEngine engine,
		List<SourceResponse> sources
) {

	public static ChatAnswerResponse from(ChatAnswer answer) {
		return new ChatAnswerResponse(
				answer.answer(),
				answer.engine(),
				answer.sources().stream()
						.map(SourceResponse::from)
						.toList()
		);
	}
}
