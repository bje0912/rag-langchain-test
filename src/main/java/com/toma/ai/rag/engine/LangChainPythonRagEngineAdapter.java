package com.toma.ai.rag.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.toma.ai.rag.config.RagProperties;
import com.toma.ai.rag.model.DocumentKind;
import com.toma.ai.rag.model.DocumentStatus;
import com.toma.ai.rag.model.RagEngine;
import com.toma.ai.rag.service.dto.ChatAnswer;
import com.toma.ai.rag.service.dto.IngestionResult;
import com.toma.ai.rag.service.dto.Source;

@Component
public class LangChainPythonRagEngineAdapter implements RagEngineAdapter {

	private final RestClient restClient;
	private final URI baseUri;
	private final HttpClient httpClient;
	private final ObjectMapper objectMapper;

	public LangChainPythonRagEngineAdapter(RagProperties ragProperties, ObjectMapper objectMapper) {
		this.baseUri = URI.create(ragProperties.python().baseUrl());
		this.restClient = RestClient.builder()
				.baseUrl(ragProperties.python().baseUrl())
				.build();
		this.httpClient = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.connectTimeout(Duration.ofSeconds(10))
				.build();
		this.objectMapper = objectMapper;
	}

	@Override
	public RagEngine engine() {
		return RagEngine.LANGCHAIN_PYTHON;
	}

	@Override
	public IngestionResult ingestPdf(String documentId, String filename, MultipartFile file) {
		MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
		body.add("documentId", documentId);
		body.add("file", new NamedByteArrayResource(readBytes(file), filename));

		PythonIngestionResponse response = execute(() -> restClient.post()
				.uri("/documents/pdf")
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(body)
				.retrieve()
				.body(PythonIngestionResponse.class));

		return ingestionResult(response, DocumentKind.PDF);
	}

	@Override
	public IngestionResult ingestUrl(String documentId, String url) {
		PythonIngestionResponse response = postJson(
				"/documents/url",
				Map.of("documentId", documentId, "url", url),
				PythonIngestionResponse.class
		);
		return ingestionResult(response, DocumentKind.URL);
	}

	@Override
	public ChatAnswer ask(String question, int topK) {
		PythonAnswerResponse response = postJson(
				"/chat/ask",
				Map.of("question", question, "topK", topK),
				PythonAnswerResponse.class
		);

		if (response == null) {
			throw new IllegalStateException("LangChain Python RAG 서버가 빈 답변 응답을 반환했습니다.");
		}

		List<Source> sources = response.sources() == null
				? List.of()
				: response.sources().stream()
						.map(source -> new Source(
								source.documentId(),
								source.source(),
								source.title(),
								source.page(),
								source.content()
						))
						.toList();
		return new ChatAnswer(response.answer(), engine(), sources);
	}

	private IngestionResult ingestionResult(PythonIngestionResponse response, DocumentKind kind) {
		if (response == null) {
			throw new IllegalStateException("LangChain Python RAG 서버가 빈 인덱싱 응답을 반환했습니다.");
		}
		String message = response.message();
		if (message == null || message.isBlank()) {
			message = kind + " 문서가 LangChain Python으로 인덱싱되었습니다.";
		}
		return new IngestionResult(response.status(), message);
	}

	private byte[] readBytes(MultipartFile file) {
		try {
			return file.getBytes();
		}
		catch (IOException ex) {
			throw new UncheckedIOException("업로드된 PDF 데이터를 읽지 못했습니다.", ex);
		}
	}

	private <T> T execute(PythonRequest<T> request) {
		try {
			return request.execute();
		}
		catch (RestClientResponseException ex) {
			throw new IllegalStateException(
					"LangChain Python RAG 서버 요청에 실패했습니다. 응답: " + ex.getResponseBodyAsString(),
					ex
			);
		}
		catch (RestClientException ex) {
			throw new IllegalStateException("LangChain Python RAG 서버 요청에 실패했습니다.", ex);
		}
	}

	private String toJson(Map<String, Object> body) {
		try {
			return objectMapper.writeValueAsString(body);
		}
		catch (JsonProcessingException ex) {
			throw new IllegalStateException("Python RAG 요청 본문을 생성하지 못했습니다.", ex);
		}
	}

	private <T> T postJson(String path, Map<String, Object> body, Class<T> responseType) {
		byte[] jsonBody = toJson(body).getBytes(StandardCharsets.UTF_8);
		HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(path))
				.version(HttpClient.Version.HTTP_1_1)
				.timeout(Duration.ofSeconds(120))
				.header("Accept", MediaType.APPLICATION_JSON_VALUE)
				.header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
				.POST(HttpRequest.BodyPublishers.ofByteArray(jsonBody))
				.build();

		try {
			HttpResponse<String> response = httpClient.send(
					request,
					HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
			);
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new IllegalStateException("LangChain Python RAG 서버 요청에 실패했습니다. 응답: " + response.body());
			}
			return objectMapper.readValue(response.body(), responseType);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("LangChain Python RAG 서버 요청에 실패했습니다.", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("LangChain Python RAG 서버 요청이 중단되었습니다.", ex);
		}
	}

	@FunctionalInterface
	private interface PythonRequest<T> {
		T execute();
	}

	private record PythonIngestionResponse(
			String id,
			String name,
			DocumentKind kind,
			RagEngine engine,
			DocumentStatus status,
			String source,
			String message,
			Integer chunkCount
	) {
	}

	private record PythonAnswerResponse(
			String answer,
			RagEngine engine,
			List<PythonSourceResponse> sources
	) {
	}

	private record PythonSourceResponse(
			String documentId,
			String source,
			String title,
			Integer page,
			String content
	) {
	}

	private static final class NamedByteArrayResource extends ByteArrayResource {

		private final String filename;

		private NamedByteArrayResource(byte[] byteArray, String filename) {
			super(byteArray);
			this.filename = filename;
		}

		@Override
		public String getFilename() {
			return filename;
		}
	}
}
