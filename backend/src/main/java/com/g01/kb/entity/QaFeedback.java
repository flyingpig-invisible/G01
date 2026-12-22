package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答题反馈表
 */
@Data
@TableName("qa_feedback")
public class QaFeedback {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private Long patientId;
    private Integer satisfaction;
    private Integer useful;
    private String comment;
    private LocalDateTime createdAt;
}