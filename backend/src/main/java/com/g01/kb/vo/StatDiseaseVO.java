package com.g01.kb.vo;

import lombok.Data;

/**
 * 病种统计下钻项：按疾病分类统计提问量、依据命中/拒答、人工/用户数据作答与命中率
 */
@Data
public class StatDiseaseVO {

    private Long diseaseId;
    private String diseaseName;
    /** 提问总数 */
    private Long total;
    /** 检索到依据的单据数（evidence_flag = FOUND） */
    private Long found;
    /** 未检索到依据的单据数（evidence_flag = NONE） */
    private Long none;
    /** 最终以“已作答”结束的单据数（status = ANSWERED，含 KB 与 USER_DATA） */
    private Long answered;
    /** 结合了用户补充数据的作答数（answer_source = USER_DATA / KB_AND_USER） */
    private Long userData;
    /** 命中率（%）= found / total */
    private Double hitRate;
    /** 拒答率（%）= none / total */
    private Double refuseRate;
    /** 已发布资料数 */
    private Long publishedDocuments;
}
