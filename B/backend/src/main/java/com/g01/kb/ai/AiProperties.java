package com.g01.kb.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 配置：base-url / api-key / 模型名均通过环境变量注入
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    private String baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";
    private String apiKey;
    private String chatModel = "qwen4-max";
    private String embeddingModel = "text-embedding-v4";
    private Integer embeddingDimension = 1024;
    private Integer timeoutSeconds = 60;
    /** 检索相似度阈值，低于该值视为无依据（实测有依据约 0.75+，无关问题约 0.48 以下） */
    private Double similarityThreshold = 0.7;
    /** 检索返回片段数 */
    private Integer topK = 3;
    /** 单次向量化最大文本数（百炼限制为 10） */
    private Integer embeddingBatchSize = 10;
}