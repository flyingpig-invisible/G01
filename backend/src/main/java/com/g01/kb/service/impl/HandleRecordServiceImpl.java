package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.g01.kb.entity.HandleRecord;
import com.g01.kb.entity.SysUser;
import com.g01.kb.mapper.HandleRecordMapper;
import com.g01.kb.mapper.SysUserMapper;
import com.g01.kb.service.HandleRecordService;
import com.g01.kb.vo.HandleRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HandleRecordServiceImpl implements HandleRecordService {

    private final HandleRecordMapper handleRecordMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public void record(String bizType, Long bizId, String action, Long handlerId, String remark) {
        HandleRecord record = new HandleRecord();
        record.setBizType(bizType);
        record.setBizId(bizId);
        record.setAction(action);
        record.setHandlerId(handlerId);
        record.setRemark(remark);
        record.setCreatedAt(LocalDateTime.now());
        handleRecordMapper.insert(record);
    }

    @Override
    public List<HandleRecordVO> listByBiz(String bizType, Long bizId) {
        List<HandleRecord> records = handleRecordMapper.selectList(new LambdaQueryWrapper<HandleRecord>()
                .eq(HandleRecord::getBizType, bizType)
                .eq(HandleRecord::getBizId, bizId)
                .orderByAsc(HandleRecord::getCreatedAt));
        return records.stream().map(record -> {
            HandleRecordVO vo = new HandleRecordVO();
            vo.setId(record.getId());
            vo.setAction(record.getAction());
            vo.setHandlerName(handlerName(record.getHandlerId()));
            vo.setRemark(record.getRemark());
            vo.setCreatedAt(record.getCreatedAt());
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