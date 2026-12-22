package com.g01.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 状态流转请求
 */
@Data
public class StatusActionDTO {

    @NotBlank(message = "目标状态不能为空")
    private String toStatus;

    @Size(max = 255, message = "备注不能超过 255 字")
    private String remark;
}