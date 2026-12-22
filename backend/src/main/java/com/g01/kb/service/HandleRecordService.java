package com.g01.kb.service;

import com.g01.kb.vo.HandleRecordVO;

import java.util.List;

public interface HandleRecordService {

    void record(String bizType, Long bizId, String action, Long handlerId, String remark);

    List<HandleRecordVO> listByBiz(String bizType, Long bizId);
}