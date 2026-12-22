package com.g01.kb.common;

/**
 * 问答单据状态：已提问 -> 已作答 -> 已反馈 / 无依据拒答 -> 转人工 -> 已关闭
 */
public enum TicketStatus {

    ASKED,
    ANSWERED,
    NO_EVIDENCE,
    TRANSFER,
    FEEDBACK,
    CLOSED
}