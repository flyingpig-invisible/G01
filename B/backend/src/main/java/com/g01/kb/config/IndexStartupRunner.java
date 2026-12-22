package com.g01.kb.config;

import com.g01.kb.ai.AiClient;
import com.g01.kb.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动时重建内存向量索引（失败不影响服务启动）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IndexStartupRunner implements ApplicationRunner {

    private final AiClient aiClient;
    private final DocumentService documentService;

    @Override
    public void run(ApplicationArguments args) {
        if (!aiClient.available()) {
            log.warn("未配置 AI_API_KEY，跳过向量索引重建，将使用关键词检索降级方案");
            return;
        }
        try {
            documentService.rebuildIndex();
        } catch (Exception e) {
            log.warn("向量索引重建失败，将使用关键词检索降级方案: {}", e.getMessage());
        }
    }
}