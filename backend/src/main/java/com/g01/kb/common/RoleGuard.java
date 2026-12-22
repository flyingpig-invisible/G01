package com.g01.kb.common;

/**
 * 角色校验工具
 */
public final class RoleGuard {

    private RoleGuard() {
    }

    public static void requireAdmin() {
        if (!UserContextHolder.get().isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    public static void requireDoctorOrAdmin() {
        UserContext context = UserContextHolder.get();
        if (!context.isDoctor() && !context.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}