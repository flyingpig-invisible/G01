package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话消息
 */
@Data
public class ChatMessageVO {

    private Long id;
    private String role;
    private String content;
    private String extra;
    private Long ticketId;
    private List<RetrievalResultVO> references;
    private LocalDateTime createdAt;
}