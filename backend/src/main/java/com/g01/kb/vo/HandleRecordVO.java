package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处理记录视图
 */
@Data
public class HandleRecordVO {

    private Long id;
    private String action;
    private String handlerName;
    private String remark;
    private LocalDateTime createdAt;
}