package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 状态变更日志表（处理人、时间、备注）
 */
@Data
@TableName("status_change_log")
public class StatusChangeLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String bizType;
    private Long bizId;
    private String fromStatus;
    private String toStatus;
    private Long handlerId;
    private String remark;
    private LocalDateTime createdAt;
}