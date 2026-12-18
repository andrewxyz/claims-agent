package com.example.claims.repository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * RAG starter: finds policy clauses by meaning. It compiles against Spring AI 2.1.0 but has not been run yet.
 * Clauses are embedded on the first search, so the app and its tests still start without Ollama.
 */
@Component
public class PolicyClauseIndex {

    public record Clause(String number, String text, double score) {
    }

    private final EmbeddingModel embeddingModel;
    private SimpleVectorStore store;

    public PolicyClauseIndex(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public synchronized List<Clause> search(String question, int topK) {
        if (store == null) {
            SimpleVectorStore fresh = SimpleVectorStore.builder(embeddingModel).build();
            fresh.add(readClauses());
            store = fresh;
        }
        return store.similaritySearch(SearchRequest.builder().query(question).topK(topK).build()).stream()
                .map(d -> new Clause((String) d.getMetadata().get("clause"), d.getText(),
                        d.getScore() == null ? 0 : d.getScore()))
                .toList();
    }

    /** One passage per "## number title" heading. */
    private static List<Document> readClauses() {
        String wording;
        try {
            wording = new ClassPathResource("policy-wording.md").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("policy-wording.md is missing", e);
        }
        List<Document> clauses = new ArrayList<>();
        String[] parts = wording.split("(?m)^## ");
        for (int i = 1; i < parts.length; i++) {
            String text = parts[i].trim();
            clauses.add(new Document(text, Map.of("clause", text.split("\\s+", 2)[0])));
        }
        return clauses;
    }
}
