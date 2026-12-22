package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问答会话表
 */
@Data
@TableName("qa_session")
public class QaSession {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String sessionNo;
    private Long patientId;
    private Long diseaseId;
    private String title;
    private Integer messageCount;
    private LocalDateTime lastTime;
    private Integer status;
    private LocalDateTime createdAt;
}