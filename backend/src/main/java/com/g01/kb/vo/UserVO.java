package com.g01.kb.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户视图（不含密码）
 */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String realName;
    private String roleCode;
    /** 科室（医生） */
    private String department;
    private String phone;
    private Integer status;
    private LocalDateTime createdAt;
}