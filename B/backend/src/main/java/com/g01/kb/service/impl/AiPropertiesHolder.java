package com.g01.kb.service.impl;

import com.g01.kb.ai.AiProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 便于 Service 读取检索相关配置
 */
@Component
@RequiredArgsConstructor
public class AiPropertiesHolder {

    private final AiProperties properties;

    public int getTopK() {
        return properties.getTopK() == null ? 3 : properties.getTopK();
    }

    public double getSimilarityThreshold() {
        return properties.getSimilarityThreshold() == null ? 0.6 : properties.getSimilarityThreshold();
    }
}