package com.example.IRCTC.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the knowledge index at startup from Markdown docs under classpath:rag/.
 * Failures are logged and never stop the booking service.
 */
@Component
public class KnowledgeIndexer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeIndexer.class);
    private static final int MAX_CHUNK_CHARS = 800;
    private static final int EMBED_BATCH = 64;

    private final VoyageEmbeddingClient embeddings;
    private final GeminiClient gemini;
    private final VectorStore store;
    private final boolean enabled;

    public KnowledgeIndexer(VoyageEmbeddingClient embeddings, GeminiClient gemini, VectorStore store,
                            @Value("${rag.enabled}") boolean enabled) {
        this.embeddings = embeddings;
        this.gemini = gemini;
        this.store = store;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("RAG disabled; skipping knowledge indexing");
            return;
        }
        if (!embeddings.isConfigured() || !gemini.isConfigured()) {
            log.warn("RAG indexing skipped because GEMINI_API_KEY or VOYAGE_API_KEY is not configured");
            return;
        }
        try {
            reindex();
        } catch (Exception e) {
            log.warn("RAG indexing failed; assistant will be unavailable until restart", e);
        }
    }

    public void reindex() throws Exception {
        List<VectorStore.Chunk> chunks = new ArrayList<>();

        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        for (Resource res : resolver.getResources("classpath:rag/*.md")) {
            String text;
            try (InputStream in = res.getInputStream()) {
                text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            for (String piece : chunkText(text)) {
                chunks.add(new VectorStore.Chunk("doc:" + res.getFilename(), piece));
            }
        }

        if (chunks.isEmpty()) {
            log.warn("No knowledge chunks found; index left unchanged");
            return;
        }

        store.ensureSchema();

        List<float[]> vectors = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i += EMBED_BATCH) {
            List<String> batch = chunks.subList(i, Math.min(i + EMBED_BATCH, chunks.size()))
                    .stream().map(VectorStore.Chunk::content).toList();
            vectors.addAll(embeddings.embed(batch, "document"));
        }

        store.replaceAll(chunks, vectors);
        log.info("RAG index rebuilt with {} chunks", chunks.size());
    }

    /** Splits on blank lines, packing paragraphs up to MAX_CHUNK_CHARS. */
    static List<String> chunkText(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String para : text.split("\\n\\s*\\n")) {
            String p = para.strip();
            if (p.isEmpty()) continue;
            if (cur.length() + p.length() > MAX_CHUNK_CHARS && cur.length() > 0) {
                out.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append("\n\n");
            cur.append(p);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
