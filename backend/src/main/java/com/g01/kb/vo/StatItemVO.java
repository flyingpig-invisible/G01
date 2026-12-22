package com.g01.kb.vo;

import lombok.Data;

/**
 * 分类统计项
 */
@Data
public class StatItemVO {

    private Long diseaseId;
    private String name;
    private Long total;
    private Long found;
    private Long none;
    private Long answered;
    /** 结合用户补充数据的作答数（answer_source = USER_DATA / KB_AND_USER） */
    private Long userData;
}