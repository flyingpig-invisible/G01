package com.g01.kb.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 疾病分类新增或修改请求
 */
@Data
public class DiseaseSaveDTO {

    @NotBlank(message = "疾病编码不能为空")
    private String diseaseCode;

    @NotBlank(message = "疾病名称不能为空")
    private String diseaseName;

    private String description;

    private Integer sortNo;
}