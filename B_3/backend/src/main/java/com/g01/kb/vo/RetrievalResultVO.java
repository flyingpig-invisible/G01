package com.g01.kb.vo;

import lombok.Data;

/**
 * 检索结果片段
 */
@Data
public class RetrievalResultVO {

    private Long documentId;
    private String documentTitle;
    private Integer chunkNo;
    private String content;
    private Double score;
}