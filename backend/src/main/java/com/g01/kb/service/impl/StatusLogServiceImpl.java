package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.g01.kb.entity.StatusChangeLog;
import com.g01.kb.entity.SysUser;
import com.g01.kb.mapper.StatusChangeLogMapper;
import com.g01.kb.mapper.SysUserMapper;
import com.g01.kb.service.StatusLogService;
import com.g01.kb.vo.StatusLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatusLogServiceImpl implements StatusLogService {

    private final StatusChangeLogMapper statusChangeLogMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public void record(String bizType, Long bizId, String fromStatus, String toStatus, Long handlerId, String remark) {
        StatusChangeLog log = new StatusChangeLog();
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setHandlerId(handlerId);
        log.setRemark(remark);
        log.setCreatedAt(LocalDateTime.now());
        statusChangeLogMapper.insert(log);
    }

    @Override
    public List<StatusLogVO> listByBiz(String bizType, Long bizId) {
        List<StatusChangeLog> logs = statusChangeLogMapper.selectList(new LambdaQueryWrapper<StatusChangeLog>()
                .eq(StatusChangeLog::getBizType, bizType)
                .eq(StatusChangeLog::getBizId, bizId)
                .orderByAsc(StatusChangeLog::getCreatedAt));
        return logs.stream().map(log -> {
            StatusLogVO vo = new StatusLogVO();
            vo.setId(log.getId());
            vo.setFromStatus(log.getFromStatus());
            vo.setToStatus(log.getToStatus());
            vo.setHandlerName(handlerName(log.getHandlerId()));
            vo.setRemark(log.getRemark());
            vo.setCreatedAt(log.getCreatedAt());
            return vo;
        }).toList();
    }

    private String handlerName(Long handlerId) {
        if (handlerId == null) {
            return "系统";
        }
        SysUser user = sysUserMapper.selectById(handlerId);
        return user == null ? "系统" : user.getRealName();
    }
}