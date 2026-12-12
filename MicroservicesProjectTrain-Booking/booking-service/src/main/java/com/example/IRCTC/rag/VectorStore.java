package com.example.IRCTC.rag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** pgvector-backed store for knowledge chunks. */
@Component
public class VectorStore {

    public record Chunk(String source, String content) {}

    private static final Set<String> SEARCH_STOP_WORDS = Set.of(
            "the", "and", "for", "from", "with", "what", "when", "where", "which", "who", "why",
            "how", "can", "could", "does", "did", "are", "was", "were", "will", "would", "should",
            "have", "has", "had", "you", "your", "our", "their", "this", "that", "these", "those",
            "about", "into", "onto", "please", "tell", "explain", "get", "want", "need", "there",
            "they", "them", "then", "than", "not", "but", "too", "also", "any", "all", "some",
            "its", "it's", "app", "use", "using", "doesn", "isn", "don", "shouldn");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final int dimension;

    public VectorStore(JdbcTemplate ragJdbcTemplate,
                       TransactionTemplate ragTransactionTemplate,
                       @Value("${rag.embedding.dimension}") int dimension) {
        this.jdbc = ragJdbcTemplate;
        this.tx = ragTransactionTemplate;
        this.dimension = dimension;
    }

    public void ensureSchema() {
        jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbc.execute("CREATE TABLE IF NOT EXISTS rag_chunks ("
                + "id BIGSERIAL PRIMARY KEY, "
                + "source TEXT NOT NULL, "
                + "content TEXT NOT NULL, "
                + "embedding vector(" + dimension + ") NOT NULL)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS rag_chunks_content_fts_idx "
                + "ON rag_chunks USING GIN (to_tsvector('english', content))");
    }

    /** Replaces the whole index in one transaction so a failed run never leaves it half-written. */
    public void replaceAll(List<Chunk> chunks, List<float[]> vectors) {
        tx.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM rag_chunks");
            for (int i = 0; i < chunks.size(); i++) {
                jdbc.update("INSERT INTO rag_chunks (source, content, embedding) VALUES (?, ?, ?::vector)",
                        chunks.get(i).source(), chunks.get(i).content(), toLiteral(vectors.get(i)));
            }
        });
    }

    public List<Chunk> search(float[] query, int topK, double maxDistance) {
        return jdbc.query(
                "SELECT source, content FROM rag_chunks "
                        + "WHERE (embedding <=> ?::vector) <= ? "
                        + "ORDER BY embedding <=> ?::vector LIMIT ?",
                (rs, n) -> new Chunk(rs.getString("source"),
                        "[" + rs.getString("source") + "]\n" + rs.getString("content")),
                toLiteral(query), maxDistance, toLiteral(query), topK);
    }

    /** Fast local-first retrieval for direct help questions; semantic search remains the fallback. */
    public List<Chunk> searchByKeywords(String question, int topK) {
        List<String> terms = Arrays.stream(question.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(term -> term.length() >= 3 && !SEARCH_STOP_WORDS.contains(term))
                .distinct()
                .limit(8)
                .toList();
        if (terms.isEmpty()) {
            return List.of();
        }

        String textQuery = terms.stream().map(term -> term + ":*").collect(Collectors.joining(" | "));
        String vectorText = "to_tsvector('english', content)";
        String searchQuery = "to_tsquery('english', ?)";
        return jdbc.query(
                "SELECT source, content FROM rag_chunks WHERE " + vectorText + " @@ " + searchQuery
                        + " ORDER BY ts_rank_cd(" + vectorText + ", " + searchQuery + ") DESC, source LIMIT ?",
                (rs, n) -> new Chunk(rs.getString("source"),
                        "[" + rs.getString("source") + "]\n" + rs.getString("content")),
                textQuery, textQuery, topK);
    }

    private static String toLiteral(float[] v) {
        return "[" + java.util.stream.IntStream.range(0, v.length)
                .mapToObj(i -> Float.toString(v[i]))
                .collect(Collectors.joining(",")) + "]";
    }
}
