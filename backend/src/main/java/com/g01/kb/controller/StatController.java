package com.g01.kb.controller;

import com.g01.kb.common.Result;
import com.g01.kb.common.RoleGuard;
import com.g01.kb.service.StatService;
import com.g01.kb.vo.StatDiseaseVO;
import com.g01.kb.vo.StatOverviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "统计")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatController {

    private final StatService statService;

    @Operation(summary = "命中率/拒答率统计（管理员/医护）")
    @GetMapping("/overview")
    public Result<StatOverviewVO> overview() {
        RoleGuard.requireDoctorOrAdmin();
        return Result.success(statService.overview());
    }

    @Operation(summary = "病种统计下钻（管理员/医护）")
    @GetMapping("/diseases")
    public Result<List<StatDiseaseVO>> diseases() {
        RoleGuard.requireDoctorOrAdmin();
        return Result.success(statService.diseases());
    }
}
