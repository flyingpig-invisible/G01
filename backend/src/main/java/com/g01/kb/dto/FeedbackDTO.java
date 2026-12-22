package com.g01.kb.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 反馈请求
 */
@Data
public class FeedbackDTO {

    @NotNull(message = "满意度不能为空")
    @Min(value = 1, message = "满意度取值为 1-5")
    @Max(value = 5, message = "满意度取值为 1-5")
    private Integer satisfaction;

    @NotNull(message = "是否解决了问题不能为空")
    @Min(value = 0, message = "取值只能是 0 或 1")
    @Max(value = 1, message = "取值只能是 0 或 1")
    private Integer useful;

    @Size(max = 255, message = "评论不能超过 255 字")
    private String comment;
}