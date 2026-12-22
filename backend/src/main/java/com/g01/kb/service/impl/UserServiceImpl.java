package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.g01.kb.common.BusinessException;
import com.g01.kb.common.PageResult;
import com.g01.kb.dto.UserQueryDTO;
import com.g01.kb.entity.SysUser;
import com.g01.kb.mapper.SysUserMapper;
import com.g01.kb.service.UserService;
import com.g01.kb.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final SysUserMapper sysUserMapper;

    @Override
    public PageResult<UserVO> page(UserQueryDTO query) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(StringUtils.hasText(query.getRoleCode()), SysUser::getRoleCode, query.getRoleCode())
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(SysUser::getUsername, query.getKeyword())
                        .or()
                        .like(SysUser::getRealName, query.getKeyword()))
                .orderByDesc(SysUser::getId);
        Page<SysUser> page = sysUserMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<UserVO> records = page.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    @Override
    public void changeStatus(Long userId, Integer status) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setStatus(status);
        update.setUpdatedAt(LocalDateTime.now());
        sysUserMapper.updateById(update);
    }

    @Override
    public List<UserVO> listDoctors(String department) {
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRoleCode, "DOCTOR")
                .eq(SysUser::getStatus, 1)
                .eq(StringUtils.hasText(department), SysUser::getDepartment, department)
                .orderByAsc(SysUser::getId));
        return users.stream().map(this::toVO).toList();
    }

    @Override
    public List<String> listDepartments() {
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getRoleCode, "DOCTOR")
                        .eq(SysUser::getStatus, 1)
                        .isNotNull(SysUser::getDepartment)
                        .select(SysUser::getDepartment))
                .stream()
                .map(SysUser::getDepartment)
                .filter(StringUtils::hasText)
                .distinct()
                .sorted()
                .toList();
    }

    private UserVO toVO(SysUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRoleCode(user.getRoleCode());
        vo.setDepartment(user.getDepartment());
        vo.setPhone(user.getPhone());
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}