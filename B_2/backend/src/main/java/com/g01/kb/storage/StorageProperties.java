package com.g01.kb.storage;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 本地文件存储配置：资料原始文件放在本地目录，数据库中只保存元数据
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    /** 上传根目录，可用环境变量 APP_STORAGE_DIR 覆盖 */
    private String uploadDir = "./data/uploads";

    /** 单文件大小上限（MB） */
    private long maxFileSizeMb = 20;
}