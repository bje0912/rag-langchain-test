package com.toma.ai.rag.repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.toma.ai.rag.model.IndexedDocument;

@Component
public class DocumentRegistry {

	private final Map<String, IndexedDocument> documents = new ConcurrentHashMap<>();

	public IndexedDocument save(IndexedDocument document) {
		documents.put(document.id(), document);
		return document;
	}

	public List<IndexedDocument> findAll() {
		return documents.values().stream()
				.sorted(Comparator.comparing(IndexedDocument::createdAt).reversed())
				.toList();
	}

	public void clear() {
		documents.clear();
	}
}
