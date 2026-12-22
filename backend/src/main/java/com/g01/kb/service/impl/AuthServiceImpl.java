package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.g01.kb.common.BusinessException;
import com.g01.kb.common.ErrorCode;
import com.g01.kb.common.UserContext;
import com.g01.kb.common.UserContextHolder;
import com.g01.kb.dto.LoginDTO;
import com.g01.kb.dto.RegisterDTO;
import com.g01.kb.entity.SysUser;
import com.g01.kb.mapper.SysUserMapper;
import com.g01.kb.security.JwtUtil;
import com.g01.kb.service.AuthService;
import com.g01.kb.vo.LoginVO;
import com.g01.kb.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Override
    @Transactional
    public UserVO register(RegisterDTO dto) {
        Long exists = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (exists != null && exists > 0) {
            throw new BusinessException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setPhone(dto.getPhone());
        String roleCode = Objects.requireNonNullElse(dto.getRoleCode(), "PATIENT");
        if ("DOCTOR".equals(roleCode)) {
            if (dto.getDepartment() == null || dto.getDepartment().isBlank()) {
                throw new BusinessException(ErrorCode.PARAM_ERROR.getCode(), "医生注册必须选择科室");
            }
            user.setDepartment(dto.getDepartment().trim());
        }
        user.setRoleCode(roleCode);
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        sysUserMapper.insert(user);
        log.info("用户注册成功, userId={}, role={}", user.getId(), user.getRoleCode());
        return toVO(user);
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            log.warn("登录失败, username={}", dto.getUsername());
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("账号已被禁用");
        }
        String token = jwtUtil.generate(user.getId(), user.getUsername(), user.getRoleCode());
        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRoleCode(user.getRoleCode());
        vo.setDepartment(user.getDepartment());
        log.info("用户登录成功, userId={}", user.getId());
        return vo;
    }

    @Override
    public UserVO currentUser() {
        UserContext context = UserContextHolder.get();
        SysUser user = sysUserMapper.selectById(context.getUserId());
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return toVO(user);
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