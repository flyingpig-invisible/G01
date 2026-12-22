package com.g01.kb.controller;

import com.g01.kb.common.Result;
import com.g01.kb.common.RoleGuard;
import com.g01.kb.dto.DiseaseSaveDTO;
import com.g01.kb.service.DiseaseService;
import com.g01.kb.vo.DiseaseVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "慢性病分类")
@RestController
@RequestMapping("/api/diseases")
@RequiredArgsConstructor
public class DiseaseController {

    private final DiseaseService diseaseService;

    @Operation(summary = "分类列表")
    @GetMapping
    public Result<List<DiseaseVO>> list() {
        return Result.success(diseaseService.list());
    }

    @Operation(summary = "分类详情")
    @GetMapping("/{id}")
    public Result<DiseaseVO> getById(@PathVariable Long id) {
        return Result.success(diseaseService.getById(id));
    }

    @Operation(summary = "新增分类（管理员）")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<DiseaseVO> create(@Valid @RequestBody DiseaseSaveDTO dto) {
        RoleGuard.requireAdmin();
        return Result.success(diseaseService.create(dto));
    }

    @Operation(summary = "修改分类（管理员）")
    @PutMapping("/{id}")
    public Result<DiseaseVO> update(@PathVariable Long id, @Valid @RequestBody DiseaseSaveDTO dto) {
        RoleGuard.requireAdmin();
        return Result.success(diseaseService.update(id, dto));
    }

    @Operation(summary = "启用/禁用分类（管理员）")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        RoleGuard.requireAdmin();
        diseaseService.changeStatus(id, status);
        return Result.success();
    }
}