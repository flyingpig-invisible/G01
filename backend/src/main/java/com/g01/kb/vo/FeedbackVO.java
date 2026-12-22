package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 反馈视图
 */
@Data
public class FeedbackVO {

    private Long id;
    private Long ticketId;
    private Integer satisfaction;
    private Integer useful;
    private String comment;
    private LocalDateTime createdAt;
}