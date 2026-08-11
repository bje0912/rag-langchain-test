package com.toma.ai.rag.controller.dto;

import com.toma.ai.rag.model.RagEngine;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ChatAskRequest(
		@NotBlank(message = "질문은 비어 있을 수 없습니다.")
		String question,

		RagEngine engine,

		@Min(value = 1, message = "topK는 최소 1 이상이어야 합니다.")
		@Max(value = 20, message = "topK는 최대 20 이하여야 합니다.")
		Integer topK
) {
}
