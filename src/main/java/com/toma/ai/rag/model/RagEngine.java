package com.toma.ai.rag.model;

import java.util.Arrays;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum RagEngine {
	LANGCHAIN_PYTHON("langchain-python"),
	SPRING_AI("spring-ai");

	private final String value;

	RagEngine(String value) {
		this.value = value;
	}

	@JsonCreator
	public static RagEngine from(String value) {
		if (value == null || value.isBlank()) {
			return LANGCHAIN_PYTHON;
		}
		return Arrays.stream(values())
				.filter(engine -> engine.value.equalsIgnoreCase(value) || engine.name().equalsIgnoreCase(value))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("지원하지 않는 RAG 엔진입니다: " + value));
	}

	@JsonValue
	public String value() {
		return value;
	}
}
