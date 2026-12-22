package com.g01.kb.controller;

import com.g01.kb.common.PageResult;
import com.g01.kb.common.Result;
import com.g01.kb.common.RoleGuard;
import com.g01.kb.dto.UserQueryDTO;
import com.g01.kb.service.UserService;
import com.g01.kb.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户管理")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "分页查询用户（管理员）")
    @GetMapping
    public Result<PageResult<UserVO>> page(@Valid UserQueryDTO query) {
        RoleGuard.requireAdmin();
        return Result.success(userService.page(query));
    }

    @Operation(summary = "启用/禁用用户（管理员）")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        RoleGuard.requireAdmin();
        userService.changeStatus(id, status);
        return Result.success();
    }
}