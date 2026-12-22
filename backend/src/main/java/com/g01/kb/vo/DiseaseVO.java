package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 疾病分类视图（含已发布资料数量）
 */
@Data
public class DiseaseVO {

    private Long id;
    private String diseaseCode;
    private String diseaseName;
    private String description;
    private Integer sortNo;
    private Integer status;
    private Long publishedCount;
    private LocalDateTime createdAt;
}