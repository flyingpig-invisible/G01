package com.g01.kb.vo;

import lombok.Data;

/**
 * 登录返回：Token 与用户信息
 */
@Data
public class LoginVO {

    private String token;
    private Long userId;
    private String username;
    private String realName;
    private String roleCode;
    /** 科室（医生） */
    private String department;
}