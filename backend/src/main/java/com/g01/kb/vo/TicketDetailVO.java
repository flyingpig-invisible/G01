package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问答单据详情：含处理记录与状态时间线
 */
@Data
public class TicketDetailVO {

    private Long id;
    private String ticketNo;
    private String patientName;
    private String diseaseName;
    private String question;
    private String answer;
    private String status;
    private String evidence;
    private String evidenceFlag;
    private String answerSource;
    private String handlerName;
    private Long doctorId;
    private String doctorName;
    private String doctorDepartment;
    private LocalDateTime answeredAt;
    private LocalDateTime createdAt;
    /** 该单据所属会话的完整上下文（供医生作答时查看） */
    private List<ChatMessageVO> contextMessages;
    private List<HandleRecordVO> handleRecords;
    private List<StatusLogVO> statusLogs;
}