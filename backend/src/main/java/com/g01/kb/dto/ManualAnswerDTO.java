package com.g01.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 人工作答请求
 */
@Data
public class ManualAnswerDTO {

    @NotBlank(message = "回答内容不能为空")
    private String answer;

    @Size(max = 255, message = "备注不能超过 255 字")
    private String remark;
}