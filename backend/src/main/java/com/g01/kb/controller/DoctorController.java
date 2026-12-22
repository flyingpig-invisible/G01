package com.g01.kb.controller;

import com.g01.kb.common.Result;
import com.g01.kb.service.UserService;
import com.g01.kb.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 医生列表：供患者转人工时按科室选择
 */
@Tag(name = "医生")
@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorController {

    private final UserService userService;

    @Operation(summary = "医生列表（可按科室筛选）")
    @GetMapping
    public Result<List<UserVO>> list(@RequestParam(required = false) String department) {
        return Result.success(userService.listDoctors(department));
    }

    @Operation(summary = "可选科室列表")
    @GetMapping("/departments")
    public Result<List<String>> departments() {
        return Result.success(userService.listDepartments());
    }
}
