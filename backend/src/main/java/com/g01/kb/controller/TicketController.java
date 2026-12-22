package com.g01.kb.controller;

import com.g01.kb.common.PageResult;
import com.g01.kb.common.Result;
import com.g01.kb.dto.FeedbackDTO;
import com.g01.kb.dto.ManualAnswerDTO;
import com.g01.kb.dto.TicketQueryDTO;
import com.g01.kb.dto.TransferDTO;
import com.g01.kb.service.TicketService;
import com.g01.kb.vo.FeedbackVO;
import com.g01.kb.vo.TicketDetailVO;
import com.g01.kb.vo.TicketVO;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "问答单据")
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @Operation(summary = "多条件分页查询问答")
    @GetMapping
    public Result<PageResult<TicketVO>> page(@Valid TicketQueryDTO query) {
        return Result.success(ticketService.page(query));
    }

    @Operation(summary = "问答详情（含处理记录与状态时间线）")
    @GetMapping("/{id}")
    public Result<TicketDetailVO> detail(@PathVariable Long id) {
        return Result.success(ticketService.detail(id));
    }

    @Operation(summary = "提交反馈")
    @PostMapping("/{id}/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public Result<FeedbackVO> feedback(@PathVariable Long id, @Valid @RequestBody FeedbackDTO dto) {
        return Result.success(ticketService.feedback(id, dto));
    }

    @Operation(summary = "转人工（可指定医生）")
    @PutMapping("/{id}/transfer")
    public Result<TicketVO> transfer(@PathVariable Long id,
                                     @Valid @RequestBody(required = false) TransferDTO dto) {
        return Result.success(ticketService.transferToHuman(id, dto));
    }

    @Operation(summary = "我的转接待办（医护/管理员）")
    @GetMapping("/transfers")
    public Result<PageResult<TicketVO>> transfers(@Valid TicketQueryDTO query) {
        return Result.success(ticketService.transfers(query));
    }

    @Operation(summary = "人工作答（仅指定医生，管理员兜底）")
    @PutMapping("/{id}/answer")
    public Result<TicketVO> manualAnswer(@PathVariable Long id, @Valid @RequestBody ManualAnswerDTO dto) {
        return Result.success(ticketService.manualAnswer(id, dto));
    }

    @Operation(summary = "关闭问答")
    @PutMapping("/{id}/close")
    public Result<TicketVO> close(@PathVariable Long id) {
        return Result.success(ticketService.close(id));
    }
}