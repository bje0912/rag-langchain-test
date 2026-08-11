package com.toma.ai.rag.service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.toma.ai.rag.config.RagProperties;
import com.toma.ai.rag.service.dto.RagHealth;

@Service
public class RagHealthService {

	private final RagProperties ragProperties;
	private final HttpClient httpClient;

	public RagHealthService(RagProperties ragProperties) {
		this.ragProperties = ragProperties;
		this.httpClient = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.connectTimeout(ragProperties.healthTimeout())
				.build();
	}

	public RagHealth health() {
		Map<String, String> details = new LinkedHashMap<>();
		boolean ollamaReady = checkHttp(ragProperties.ollama().baseUrl() + "/api/tags", "ollama", details);
		boolean pythonReady = checkHttp(ragProperties.python().baseUrl() + "/health", "python", details);
		boolean databaseReady = checkTcp(
				ragProperties.database().host(),
				ragProperties.database().port(),
				"database",
				details
		);

		details.put("spring-ai", "configured for later Step 6 implementation");
		return new RagHealth(ollamaReady, databaseReady, pythonReady, true, details);
	}

	private boolean checkHttp(String url, String name, Map<String, String> details) {
		try {
			HttpRequest request = HttpRequest.newBuilder(URI.create(url))
					.version(HttpClient.Version.HTTP_1_1)
					.timeout(ragProperties.healthTimeout())
					.GET()
					.build();
			HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
			boolean ready = response.statusCode() >= 200 && response.statusCode() < 300;
			details.put(name, "HTTP " + response.statusCode());
			return ready;
		}
		catch (IOException | InterruptedException | IllegalArgumentException ex) {
			if (ex instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			details.put(name, ex.getClass().getSimpleName() + ": " + ex.getMessage());
			return false;
		}
	}

	private boolean checkTcp(String host, int port, String name, Map<String, String> details) {
		Duration timeout = ragProperties.healthTimeout();
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress(host, port), (int) timeout.toMillis());
			details.put(name, "TCP " + host + ":" + port + " reachable");
			return true;
		}
		catch (IOException ex) {
			details.put(name, ex.getClass().getSimpleName() + ": " + ex.getMessage());
			return false;
		}
	}
}
