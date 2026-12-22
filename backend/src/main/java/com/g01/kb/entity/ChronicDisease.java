package com.g01.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 慢性病分类表（主数据）
 */
@Data
@TableName("chronic_disease")
public class ChronicDisease {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String diseaseCode;
    private String diseaseName;
    private String description;
    private Integer sortNo;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}