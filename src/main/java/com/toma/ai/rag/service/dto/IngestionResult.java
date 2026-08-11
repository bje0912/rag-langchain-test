package com.toma.ai.rag.service.dto;

import com.toma.ai.rag.model.DocumentStatus;

public record IngestionResult(
		DocumentStatus status,
		String message
) {

	public IngestionResult {
		if (status == null) {
			status = DocumentStatus.REGISTERED;
		}
		if (message == null || message.isBlank()) {
			message = "문서 등록이 완료되었습니다.";
		}
	}

	public static IngestionResult registered(String message) {
		return new IngestionResult(DocumentStatus.REGISTERED, message);
	}

	public static IngestionResult indexed(String message) {
		return new IngestionResult(DocumentStatus.INDEXED, message);
	}
}
