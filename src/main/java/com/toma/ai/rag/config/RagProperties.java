package com.toma.ai.rag.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.toma.ai.rag.model.RagEngine;

@ConfigurationProperties(prefix = "rag")
public record RagProperties(
		String defaultEngine,
		Python python,
		Ollama ollama,
		Database database,
		Health health,
		Retrieval retrieval
) {

	public RagProperties {
		if (defaultEngine == null || defaultEngine.isBlank()) {
			defaultEngine = "langchain-python";
		}
		if (python == null) {
			python = new Python("http://localhost:8001");
		}
		if (ollama == null) {
			ollama = new Ollama("http://localhost:11434");
		}
		if (database == null) {
			database = new Database("localhost", 5432);
		}
		if (health == null) {
			health = new Health(1000);
		}
		if (retrieval == null) {
			retrieval = new Retrieval(5);
		}
	}

	public RagEngine defaultRagEngine() {
		return RagEngine.from(defaultEngine);
	}

	public Duration healthTimeout() {
		return Duration.ofMillis(health.timeoutMillis());
	}

	public record Python(String baseUrl) {
		public Python {
			if (baseUrl == null || baseUrl.isBlank()) {
				baseUrl = "http://localhost:8001";
			}
		}
	}

	public record Ollama(String baseUrl) {
		public Ollama {
			if (baseUrl == null || baseUrl.isBlank()) {
				baseUrl = "http://localhost:11434";
			}
		}
	}

	public record Database(String host, int port) {
		public Database {
			if (host == null || host.isBlank()) {
				host = "localhost";
			}
			if (port <= 0) {
				port = 5432;
			}
		}
	}

	public record Health(int timeoutMillis) {
		public Health {
			if (timeoutMillis <= 0) {
				timeoutMillis = 1000;
			}
		}
	}

	public record Retrieval(int topK) {
		public Retrieval {
			if (topK <= 0) {
				topK = 5;
			}
		}
	}
}
