package com.toma.ai.rag.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.toma.ai.rag.controller.dto.ChatAnswerResponse;
import com.toma.ai.rag.controller.dto.ChatAskRequest;
import com.toma.ai.rag.service.RagGatewayService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

	private final RagGatewayService ragGatewayService;

	public ChatController(RagGatewayService ragGatewayService) {
		this.ragGatewayService = ragGatewayService;
	}

	@PostMapping("/ask")
	public ChatAnswerResponse ask(@Valid @RequestBody ChatAskRequest request) {
		return ChatAnswerResponse.from(ragGatewayService.ask(request.question(), request.engine(), request.topK()));
	}
}
