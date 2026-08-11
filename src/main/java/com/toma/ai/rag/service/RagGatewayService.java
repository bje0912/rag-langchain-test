package com.toma.ai.rag.service;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.toma.ai.rag.config.RagProperties;
import com.toma.ai.rag.engine.RagEngineAdapter;
import com.toma.ai.rag.model.DocumentKind;
import com.toma.ai.rag.model.DocumentStatus;
import com.toma.ai.rag.model.IndexedDocument;
import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.repository.DocumentRegistry;
import com.toma.ai.rag.service.dto.ChatAnswer;
import com.toma.ai.rag.service.dto.DocumentResult;
import com.toma.ai.rag.service.dto.IngestionResult;

@Service
public class RagGatewayService {

	private final DocumentRegistry documentRegistry;
	private final RagProperties ragProperties;
	private final Map<RagEngine, RagEngineAdapter> adapters;

	public RagGatewayService(
			DocumentRegistry documentRegistry,
			RagProperties ragProperties,
			List<RagEngineAdapter> adapters
	) {
		this.documentRegistry = documentRegistry;
		this.ragProperties = ragProperties;
		this.adapters = adapters.stream()
				.collect(Collectors.toUnmodifiableMap(RagEngineAdapter::engine, Function.identity()));
	}

	public DocumentResult ingestPdf(MultipartFile file, RagEngine requestedEngine) {
		if (file == null || file.isEmpty()) {
			throw new IllegalArgumentException("PDF 파일은 비어 있을 수 없습니다.");
		}
		if (!isPdf(file)) {
			throw new IllegalArgumentException("PDF 파일만 지원합니다.");
		}

		RagEngine engine = resolveEngine(requestedEngine);
		String documentId = UUID.randomUUID().toString();
		String name = file.getOriginalFilename();
		if (name == null || name.isBlank()) {
			name = "uploaded.pdf";
		}
		IngestionResult ingestionResult = adapter(engine).ingestPdf(documentId, name, file);

		IndexedDocument document = registerDocument(
				documentId,
				name,
				DocumentKind.PDF,
				engine,
				name,
				ingestionResult.status(),
				ingestionResult.message()
		);
		return DocumentResult.from(document);
	}

	public DocumentResult ingestUrl(String url, RagEngine requestedEngine) {
		URI uri = parseHttpUrl(url);
		RagEngine engine = resolveEngine(requestedEngine);
		String documentId = UUID.randomUUID().toString();
		IngestionResult ingestionResult = adapter(engine).ingestUrl(documentId, uri.toString());
		IndexedDocument document = registerDocument(
				documentId,
				uri.toString(),
				DocumentKind.URL,
				engine,
				uri.toString(),
				ingestionResult.status(),
				ingestionResult.message()
		);
		return DocumentResult.from(document);
	}

	public List<DocumentResult> findDocuments() {
		return documentRegistry.findAll().stream()
				.map(DocumentResult::from)
				.toList();
	}

	public ChatAnswer ask(String question, RagEngine requestedEngine, Integer requestedTopK) {
		RagEngine engine = resolveEngine(requestedEngine);
		int topK = requestedTopK == null ? ragProperties.retrieval().topK() : requestedTopK;
		return adapter(engine).ask(question, topK);
	}

	private IndexedDocument registerDocument(
			String id,
			String name,
			DocumentKind kind,
			RagEngine engine,
			String source,
			DocumentStatus status,
			String message
	) {
		return documentRegistry.save(new IndexedDocument(
				id,
				name,
				kind,
				engine,
				status,
				source,
				message,
				Instant.now()
		));
	}

	private RagEngine resolveEngine(RagEngine requestedEngine) {
		return requestedEngine == null ? ragProperties.defaultRagEngine() : requestedEngine;
	}

	private RagEngineAdapter adapter(RagEngine engine) {
		RagEngineAdapter adapter = adapters.get(engine);
		if (adapter == null) {
			throw new IllegalArgumentException("지원하지 않는 RAG 엔진입니다: " + engine.value());
		}
		return adapter;
	}

	private boolean isPdf(MultipartFile file) {
		String contentType = file.getContentType();
		String filename = file.getOriginalFilename();
		return "application/pdf".equalsIgnoreCase(contentType)
				|| (filename != null && filename.toLowerCase().endsWith(".pdf"));
	}

	private URI parseHttpUrl(String value) {
		URI uri;
		try {
			uri = URI.create(value);
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("URL 형식이 올바르지 않습니다.", ex);
		}
		String scheme = uri.getScheme();
		if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
			throw new IllegalArgumentException("URL 프로토콜은 http 또는 https여야 합니다.");
		}
		if (uri.getHost() == null || uri.getHost().isBlank()) {
			throw new IllegalArgumentException("URL 호스트가 필요합니다.");
		}
		return uri;
	}
}
