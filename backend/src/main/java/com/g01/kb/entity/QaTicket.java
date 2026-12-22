package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问答单据表（业务单据）：所有提问都会生成单据
 */
@Data
@TableName("qa_ticket")
public class QaTicket {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private Long patientId;
    private Long diseaseId;
    private Long sessionId;
    private String question;
    private String answer;
    private String status;
    private String evidence;
    /** 依据标记：FOUND 检索到 / NONE 未检索到 */
    private String evidenceFlag;
    /** 作答依据来源：KB / USER_DATA / KB_AND_USER / NONE */
    private String answerSource;
    private Long handlerId;
    /** 转人工时患者选定的医生（逻辑外键 sys_user.id） */
    private Long doctorId;
    private LocalDateTime answeredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Version
    private Integer version;
}