package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识资料表（主数据）：原始文件存本地目录，表内只存元数据
 */
@Data
@TableName("kb_document")
public class KbDocument {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long diseaseId;
    private String title;
    /** 本地存储的相对路径 */
    private String filePath;
    /** 原始文件名 */
    private String fileName;
    private Long fileSize;
    /** 文件内容 SHA-256，用于防止同一文件重复上传 */
    private String fileHash;
    private String source;
    private Long uploaderId;
    private String status;
    private String rejectReason;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Version
    private Integer version;
}