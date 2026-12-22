package com.g01.kb.vo;

import lombok.Data;

import java.util.List;

/**
 * 会话提问返回：会话、用户消息、AI 回复
 */
@Data
public class ChatAnswerVO {

    private Long sessionId;
    private String sessionTitle;
    private ChatMessageVO userMessage;
    private ChatMessageVO answerMessage;
}