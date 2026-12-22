package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 状态变更日志视图
 */
@Data
public class StatusLogVO {

    private Long id;
    private String fromStatus;
    private String toStatus;
    private String handlerName;
    private String remark;
    private LocalDateTime createdAt;
}