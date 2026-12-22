package com.g01.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 上传知识资料的表单字段（文件通过 multipart 单独提交）
 */
@Data
public class DocumentCreateDTO {

    @NotNull(message = "疾病分类不能为空")
    private Long diseaseId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题不能超过 128 字")
    private String title;

    @Size(max = 255, message = "来源不能超过 255 字")
    private String source;
}