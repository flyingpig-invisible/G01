package com.g01.kb.service;

import com.g01.kb.vo.StatusLogVO;

import java.util.List;

public interface StatusLogService {

    void record(String bizType, Long bizId, String fromStatus, String toStatus, Long handlerId, String remark);

    List<StatusLogVO> listByBiz(String bizType, Long bizId);
}