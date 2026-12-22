package com.g01.kb.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 转人工请求：患者可指定一位医生
 */
@Data
public class TransferDTO {

    /** 患者选定的医生 id，为空表示不指定（进入公共待办） */
    private Long doctorId;

    @Size(max = 255, message = "备注不能超过 255 字")
    private String remark;
}
