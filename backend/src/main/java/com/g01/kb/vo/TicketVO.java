package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问答单据视图
 */
@Data
public class TicketVO {

    private Long id;
    private String ticketNo;
    private Long patientId;
    private String patientName;
    private String diseaseName;
    private String question;
    private String answer;
    private String status;
    private String evidence;
    private String evidenceFlag;
    private String answerSource;
    private String handlerName;
    /** 转人工指派的医生 */
    private Long doctorId;
    private String doctorName;
    private String doctorDepartment;
    private LocalDateTime answeredAt;
    private LocalDateTime createdAt;
}