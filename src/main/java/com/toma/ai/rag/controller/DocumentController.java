package com.toma.ai.rag.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.toma.ai.rag.controller.dto.DocumentResponse;
import com.toma.ai.rag.controller.dto.UrlIngestionRequest;
import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.service.RagGatewayService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

	private final RagGatewayService ragGatewayService;

	public DocumentController(RagGatewayService ragGatewayService) {
		this.ragGatewayService = ragGatewayService;
	}

	@PostMapping(value = "/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public DocumentResponse ingestPdf(
			@RequestPart("file") MultipartFile file,
			@RequestParam(required = false) RagEngine engine
	) {
		return DocumentResponse.from(ragGatewayService.ingestPdf(file, engine));
	}

	@PostMapping("/url")
	public DocumentResponse ingestUrl(@Valid @RequestBody UrlIngestionRequest request) {
		return DocumentResponse.from(ragGatewayService.ingestUrl(request.url(), request.engine()));
	}

	@GetMapping
	public List<DocumentResponse> documents() {
		return ragGatewayService.findDocuments().stream()
				.map(DocumentResponse::from)
				.toList();
	}
}
