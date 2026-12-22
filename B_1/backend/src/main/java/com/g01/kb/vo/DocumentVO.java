package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资料视图（多表关联：疾病名称、上传人姓名）
 */
@Data
public class DocumentVO {

    private Long id;
    private Long diseaseId;
    private String diseaseName;
    private String title;
    private String fileName;
    private Long fileSize;
    private String source;
    private Long uploaderId;
    private String uploaderName;
    private String status;
    private String rejectReason;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
}