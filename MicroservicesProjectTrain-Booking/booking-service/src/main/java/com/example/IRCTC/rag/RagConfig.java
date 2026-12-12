package com.example.IRCTC.rag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Wiring for the RAG assistant. The pgvector store uses its own JdbcTemplate
 * (not a DataSource bean) so it does not disturb the MySQL auto-configuration.
 */
@Configuration
public class RagConfig {

    @Bean
    public RestClient voyageRestClient(@Value("${rag.voyage.api-key:}") String apiKey,
                                       @Value("${rag.voyage.base-url}") String baseUrl,
                                       @Value("${rag.voyage.read-timeout-ms:20000}") int readTimeoutMillis) {
        return RestClient.builder()
                .requestFactory(providerRequestFactory(readTimeoutMillis))
                .baseUrl(baseUrl)
                .defaultHeader("Accept", "application/json")
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
    }

    @Bean
    public RestClient geminiRestClient(@Value("${rag.gemini.api-key:}") String apiKey,
                                       @Value("${rag.gemini.base-url}") String baseUrl,
                                       @Value("${rag.gemini.read-timeout-ms:45000}") int readTimeoutMillis) {
        return RestClient.builder()
                .requestFactory(providerRequestFactory(readTimeoutMillis))
                .baseUrl(baseUrl)
                .defaultHeader("Accept", "application/json")
                .defaultHeader("x-goog-api-key", apiKey)
                .build();
    }

    /**
     * Built as plain objects, not a DataSource bean, so Spring Boot's MySQL
     * DataSource auto-configuration is not disabled.
     */
    @Bean
    public JdbcTemplate ragJdbcTemplate(@Value("${rag.vector.url}") String url,
                                        @Value("${rag.vector.username}") String username,
                                        @Value("${rag.vector.password}") String password) {
        return new JdbcTemplate(ragDataSource(url, username, password));
    }

    /** Shares the JdbcTemplate's DataSource so the transaction covers its statements. */
    @Bean
    public TransactionTemplate ragTransactionTemplate(JdbcTemplate ragJdbcTemplate) {
        return new TransactionTemplate(new DataSourceTransactionManager(ragJdbcTemplate.getDataSource()));
    }

    private static DataSource ragDataSource(String url, String username, String password) {
        return new DriverManagerDataSource(url, username, password);
    }

    private static ClientHttpRequestFactory providerRequestFactory(int readTimeoutMillis) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4_000);
        factory.setReadTimeout(readTimeoutMillis);
        return factory;
    }
}
