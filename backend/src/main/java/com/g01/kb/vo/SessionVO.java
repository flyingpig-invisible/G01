package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表项
 */
@Data
public class SessionVO {

    private Long id;
    private String title;
    private Long diseaseId;
    private String diseaseName;
    private Integer messageCount;
    private LocalDateTime lastTime;
    private LocalDateTime createdAt;
}