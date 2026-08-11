package com.toma.ai.rag.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.toma.ai.rag.controller.dto.RagHealthResponse;
import com.toma.ai.rag.service.RagHealthService;

@RestController
@RequestMapping("/api/rag")
public class RagHealthController {

	private final RagHealthService ragHealthService;

	public RagHealthController(RagHealthService ragHealthService) {
		this.ragHealthService = ragHealthService;
	}

	@GetMapping("/health")
	public RagHealthResponse health() {
		return RagHealthResponse.from(ragHealthService.health());
	}
}
