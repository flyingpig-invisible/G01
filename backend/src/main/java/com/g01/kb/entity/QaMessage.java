package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话消息表
 */
@Data
@TableName("qa_message")
public class QaMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sessionId;
    private Long ticketId;
    private String role;
    private String content;
    private String evidence;
    private String extra;
    private LocalDateTime createdAt;
}