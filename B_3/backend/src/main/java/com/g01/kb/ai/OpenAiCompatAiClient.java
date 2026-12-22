package com.g01.kb.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 基于 OpenAI 兼容协议的实现（阿里云百炼兼容模式）
 */
@Slf4j
@Component
public class OpenAiCompatAiClient implements AiClient {

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiCompatAiClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public boolean available() {
        return properties.getApiKey() != null && !properties.getApiKey().isBlank();
    }

    @Override
    public String chat(String systemPrompt, String userPrompt) {
        ensureAvailable();
        try {
            Map<String, Object> body = Map.of(
                    "model", properties.getChatModel(),
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)
                    ),
                    "temperature", 0.2
            );
            JsonNode node = post("/chat/completions", body);
            return node.path("choices").path(0).path("message").path("content").asText("");
        } catch (Exception e) {
            log.error("调用对话模型失败: {}", e.getMessage());
            throw new IllegalStateException("AI 对话服务调用失败", e);
        }
    }

    @Override
    public List<Double> embed(String text) {
        List<List<Double>> result = embedBatch(List.of(text));
        return result.isEmpty() ? List.of() : result.get(0);
    }

    @Override
    public List<List<Double>> embedBatch(List<String> texts) {
        ensureAvailable();
        List<List<Double>> vectors = new ArrayList<>();
        int batchSize = properties.getEmbeddingBatchSize() == null ? 10 : properties.getEmbeddingBatchSize();
        for (int start = 0; start < texts.size(); start += batchSize) {
            List<String> batch = texts.subList(start, Math.min(start + batchSize, texts.size()));
            vectors.addAll(embedChunk(batch));
        }
        return vectors;
    }

    private List<List<Double>> embedChunk(List<String> batch) {
        try {
            Map<String, Object> body = Map.of(
                    "model", properties.getEmbeddingModel(),
                    "input", batch,
                    "dimensions", properties.getEmbeddingDimension(),
                    "encoding_format", "float"
            );
            JsonNode node = post("/embeddings", body);
            List<List<Double>> vectors = new ArrayList<>();
            for (JsonNode item : node.path("data")) {
                List<Double> vector = new ArrayList<>();
                item.path("embedding").forEach(v -> vector.add(v.asDouble()));
                vectors.add(vector);
            }
            return vectors;
        } catch (Exception e) {
            log.error("调用向量模型失败: {}", e.getMessage());
            throw new IllegalStateException("AI 向量化服务调用失败", e);
        }
    }

    private JsonNode post(String path, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(properties.getBaseUrl() + path))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .header("Authorization", "Bearer " + properties.getApiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            log.error("AI 接口返回异常: status={}, body={}", response.statusCode(), response.body());
            throw new IllegalStateException("AI 接口返回状态码 " + response.statusCode());
        }
        return objectMapper.readTree(response.body());
    }

    private void ensureAvailable() {
        if (!available()) {
            throw new IllegalStateException("未配置 AI_API_KEY");
        }
    }
}