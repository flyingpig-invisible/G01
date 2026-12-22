package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资料详情：文件信息 + 从本地文件抽取的正文
 */
@Data
public class DocumentDetailVO {

    private Long id;
    private Long diseaseId;
    private String diseaseName;
    private String title;
    private String fileName;
    private Long fileSize;
    private String contentType;
    private Integer chunkCount;
    private String content;
    private String source;
    private String uploaderName;
    private String status;
    private String rejectReason;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
}