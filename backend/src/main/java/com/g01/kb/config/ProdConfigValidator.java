package com.g01.kb.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 生产环境启动校验（fail-fast）
 * <p>
 * Spring 遇到无法解析的占位符 ${DB_URL} 时会原样保留为字面量，导致应用看似启动成功、
 * 直到第一次访问数据库才报错。这里在容器启动阶段显式校验关键配置：
 * 缺失或仍是未解析占位符时直接抛异常终止启动。
 */
@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProdConfigValidator {

    /** 配置项 → 对应环境变量名（用于提示） */
    private static final List<String[]> REQUIRED = List.of(
            new String[]{"spring.datasource.url", "DB_URL"},
            new String[]{"spring.datasource.username", "DB_USERNAME"},
            new String[]{"spring.datasource.password", "DB_PASSWORD"},
            new String[]{"jwt.secret", "JWT_SECRET"},
            new String[]{"app.storage.upload-dir", "APP_STORAGE_DIR"});

    private final Environment environment;

    @PostConstruct
    public void validate() {
        List<String> missing = new ArrayList<>();
        List<String> unresolved = new ArrayList<>();
        for (String[] item : REQUIRED) {
            String key = item[0];
            String envName = item[1];
            String value;
            try {
                value = environment.getProperty(key);
            } catch (IllegalArgumentException ex) {
                // 占位符无法解析（环境变量缺失），Environment 取值时会直接抛异常
                unresolved.add(envName);
                continue;
            }
            if (value == null || value.isBlank()) {
                missing.add(envName);
            } else if (value.contains("${")) {
                unresolved.add(envName);
            }
        }
        if (!missing.isEmpty() || !unresolved.isEmpty()) {
            List<String> parts = new ArrayList<>();
            if (!missing.isEmpty()) {
                parts.add("缺少环境变量 " + String.join("、", missing));
            }
            if (!unresolved.isEmpty()) {
                parts.add("环境变量未生效 " + String.join("、", unresolved));
            }
            throw new IllegalStateException("生产环境配置校验失败，拒绝启动：" + String.join("；", parts)
                    + "（请注入 DB_URL / DB_USERNAME / DB_PASSWORD / JWT_SECRET / APP_STORAGE_DIR）");
        }
        String secret = environment.getProperty("jwt.secret");
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("生产环境配置校验失败，拒绝启动：JWT_SECRET 长度至少 32 字节");
        }
    }
}
