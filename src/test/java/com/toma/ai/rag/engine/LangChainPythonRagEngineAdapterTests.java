package com.toma.ai.rag.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.toma.ai.rag.config.RagProperties;
import com.toma.ai.rag.config.RagProperties.Python;
import com.toma.ai.rag.model.DocumentStatus;
import com.toma.ai.rag.service.dto.ChatAnswer;
import com.toma.ai.rag.service.dto.IngestionResult;

@DisplayName("LangChain Python RAG 엔진 어댑터 테스트")
class LangChainPythonRagEngineAdapterTests {

	private HttpServer server;

	@AfterEach
	void tearDown() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	@DisplayName("URL 인덱싱 요청을 Python 서버 계약에 맞춰 전달하고 결과를 매핑한다")
	void ingestUrlCallsPythonServerAndMapsResponse() throws Exception {
		AtomicReference<String> requestBody = new AtomicReference<>();
		server = startServer(exchange -> {
			requestBody.set(readBody(exchange));
			writeJson(exchange, """
					{
					  "id": "doc-1",
					  "name": "Example",
					  "kind": "URL",
					  "engine": "langchain-python",
					  "status": "INDEXED",
					  "source": "https://example.com/reference",
					  "message": "URL 문서를 1개의 청크로 인덱싱했습니다.",
					  "chunkCount": 1
					}
					""");
		}, null);

		LangChainPythonRagEngineAdapter adapter = newAdapter(server);
		IngestionResult result = adapter.ingestUrl("doc-1", "https://example.com/reference");

		assertThat(result.status()).isEqualTo(DocumentStatus.INDEXED);
		assertThat(result.message()).contains("인덱싱");
		assertThat(requestBody.get()).contains("\"documentId\":\"doc-1\"");
		assertThat(requestBody.get()).contains("\"url\":\"https://example.com/reference\"");
	}

	@Test
	@DisplayName("질문 요청 결과의 답변과 출처를 Spring 공통 DTO로 매핑한다")
	void askCallsPythonServerAndMapsSources() throws Exception {
		server = startServer(null, exchange -> writeJson(exchange, """
				{
				  "answer": "answer from python",
				  "engine": "langchain-python",
				  "sources": [
				    {
				      "documentId": "doc-1",
				      "source": "sample.pdf",
				      "title": "Sample PDF",
				      "page": 2,
				      "content": "source chunk"
				    }
				  ]
				}
				"""));

		LangChainPythonRagEngineAdapter adapter = newAdapter(server);
		ChatAnswer answer = adapter.ask("What is RAG?", 3);

		assertThat(answer.answer()).isEqualTo("answer from python");
		assertThat(answer.sources()).hasSize(1);
		assertThat(answer.sources().get(0).documentId()).isEqualTo("doc-1");
		assertThat(answer.sources().get(0).title()).isEqualTo("Sample PDF");
		assertThat(answer.sources().get(0).page()).isEqualTo(2);
	}

	private HttpServer startServer(ExchangeHandler ingestUrlHandler, ExchangeHandler askHandler) throws IOException {
		HttpServer httpServer = HttpServer.create(new InetSocketAddress(0), 0);
		if (ingestUrlHandler != null) {
			httpServer.createContext("/documents/url", ingestUrlHandler::handle);
		}
		if (askHandler != null) {
			httpServer.createContext("/chat/ask", askHandler::handle);
		}
		httpServer.start();
		return httpServer;
	}

	private LangChainPythonRagEngineAdapter newAdapter(HttpServer httpServer) {
		String baseUrl = "http://localhost:" + httpServer.getAddress().getPort();
		return new LangChainPythonRagEngineAdapter(new RagProperties(
				"langchain-python",
				new Python(baseUrl),
				null,
				null,
				null,
				null
		), new ObjectMapper());
	}

	private String readBody(HttpExchange exchange) throws IOException {
		return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
	}

	private void writeJson(HttpExchange exchange, String json) throws IOException {
		byte[] response = json.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(200, response.length);
		exchange.getResponseBody().write(response);
		exchange.close();
	}

	@FunctionalInterface
	private interface ExchangeHandler {
		void handle(HttpExchange exchange) throws IOException;
	}
}
