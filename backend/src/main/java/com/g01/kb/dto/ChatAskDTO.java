package com.g01.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 会话提问请求
 */
@Data
public class ChatAskDTO {

    /** 为空表示新建会话 */
    private Long sessionId;

    private Long diseaseId;

    @NotBlank(message = "问题不能为空")
    @Size(max = 500, message = "问题不能超过 500 字")
    private String question;
}