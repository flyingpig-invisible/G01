package com.g01.kb.common;

/**
 * 资料状态：草稿 -> 待审核 -> 已发布 / 已驳回 -> 已下线
 */
public enum DocumentStatus {

    DRAFT,
    PENDING,
    PUBLISHED,
    REJECTED,
    OFFLINE
}