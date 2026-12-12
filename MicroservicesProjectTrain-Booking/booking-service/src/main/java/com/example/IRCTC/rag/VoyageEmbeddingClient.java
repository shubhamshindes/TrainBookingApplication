package com.example.IRCTC.rag;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Calls the Voyage AI embeddings REST API used by the RAG vector index. */
@Component
public class VoyageEmbeddingClient {

    private final RestClient client;
    private final String model;
    private final String apiKey;

    public VoyageEmbeddingClient(@Qualifier("voyageRestClient") RestClient client,
                                 @Value("${rag.voyage.api-key:}") String apiKey,
                                 @Value("${rag.voyage.model}") String model) {
        this.client = client;
        this.apiKey = apiKey;
        this.model = model;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** @param inputType "document" when indexing, "query" when searching. */
    @SuppressWarnings("unchecked")
    public List<float[]> embed(List<String> texts, String inputType) {
        Map<String, Object> body = Map.of("input", texts, "model", model, "input_type", inputType);
        Map<String, Object> resp = client.post()
                .uri("/embeddings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        if (resp == null || resp.get("data") == null) {
            throw new IllegalStateException("Empty embedding response from Voyage");
        }
        List<Map<String, Object>> data = (List<Map<String, Object>>) resp.get("data");
        List<float[]> out = new ArrayList<>(data.size());
        for (Map<String, Object> item : data) {
            List<Number> values = (List<Number>) item.get("embedding");
            float[] vec = new float[values.size()];
            for (int i = 0; i < vec.length; i++) {
                vec[i] = values.get(i).floatValue();
            }
            out.add(vec);
        }
        return out;
    }
}
