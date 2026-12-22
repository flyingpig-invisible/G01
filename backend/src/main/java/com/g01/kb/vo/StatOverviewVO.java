package com.g01.kb.vo;

import lombok.Data;

import java.util.List;

/**
 * 统计总览：命中率、拒答率及按疾病分组
 */
@Data
public class StatOverviewVO {

    private Long totalTickets;
    private Long answeredTickets;
    private Long refusedTickets;
    private Long kbEvidenceTickets;
    private Long userDataTickets;
    private Double hitRate;
    private Double refuseRate;
    private Long publishedDocuments;
    private List<StatItemVO> diseaseStats;
}