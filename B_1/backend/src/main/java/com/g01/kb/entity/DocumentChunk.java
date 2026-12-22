package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资料切片表：存放从本地文件抽取的纯文本片段与向量，用于检索与索引重建
 */
@Data
@TableName("document_chunk")
public class DocumentChunk {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long documentId;
    private Integer chunkNo;
    private String content;
    private String embedding;
    private String embeddingModel;
    private LocalDateTime createdAt;
}