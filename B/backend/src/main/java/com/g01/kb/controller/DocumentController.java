package com.g01.kb.controller;

import com.g01.kb.common.PageResult;
import com.g01.kb.common.Result;
import com.g01.kb.common.RoleGuard;
import com.g01.kb.dto.DocumentCreateDTO;
import com.g01.kb.dto.DocumentQueryDTO;
import com.g01.kb.dto.StatusActionDTO;
import com.g01.kb.service.DocumentService;
import com.g01.kb.vo.DocumentDetailVO;
import com.g01.kb.vo.DocumentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "知识资料")
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @Operation(summary = "获取上传配置（医护/管理员）")
    @GetMapping("/upload-options")
    public Result<Map<String, Object>> uploadOptions() {
        RoleGuard.requireDoctorOrAdmin();
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("allowedExtensions", List.of("md", "markdown", "txt", "pdf", "docx"));
        options.put("maxFileSizeMb", 20);
        return Result.success(options);
    }

    @Operation(summary = "上传资料文件（医护/管理员，支持 md/txt/pdf/docx）")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Result<DocumentVO> create(@Valid @RequestPart("meta") DocumentCreateDTO meta,
                                     @RequestPart("file") MultipartFile file) {
        RoleGuard.requireDoctorOrAdmin();
        return Result.success(documentService.create(meta, file));
    }

    @Operation(summary = "多条件分页查询资料")
    @GetMapping
    public Result<PageResult<DocumentVO>> page(@Valid DocumentQueryDTO query) {
        return Result.success(documentService.page(query));
    }

    @Operation(summary = "资料详情（含文件正文）")
    @GetMapping("/{id}")
    public Result<DocumentDetailVO> detail(@PathVariable Long id) {
        return Result.success(documentService.detail(id));
    }

    @Operation(summary = "资料状态流转")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusActionDTO action) {
        documentService.changeStatus(id, action);
        return Result.success();
    }

    @Operation(summary = "删除资料（管理员可删任意；医生仅可删自己未发布的）")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        documentService.delete(id);
    }

    @Operation(summary = "重建向量索引（管理员）")
    @PostMapping("/reindex")
    public Result<Void> reindex() {
        RoleGuard.requireAdmin();
        documentService.rebuildIndex();
        return Result.success();
    }
}