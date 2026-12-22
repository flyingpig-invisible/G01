package com.g01.kb.common;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 当前登录用户上下文，由拦截器写入
 */
@Data
@AllArgsConstructor
public class UserContext {

    private Long userId;
    private String username;
    private String roleCode;

    public boolean isAdmin() {
        return "ADMIN".equals(roleCode);
    }

    public boolean isDoctor() {
        return "DOCTOR".equals(roleCode);
    }

    public boolean isPatient() {
        return "PATIENT".equals(roleCode);
    }
}