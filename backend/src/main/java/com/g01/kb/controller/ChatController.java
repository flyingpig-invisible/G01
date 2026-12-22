package com.g01.kb.controller;

import com.g01.kb.common.Result;
import com.g01.kb.dto.ChatAskDTO;
import com.g01.kb.dto.SessionRenameDTO;
import com.g01.kb.provider.AnswerProvider;
import com.g01.kb.service.ChatService;
import com.g01.kb.vo.ChatAnswerVO;
import com.g01.kb.vo.ChatMessageVO;
import com.g01.kb.vo.SessionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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

@Tag(name = "会话问答")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @Operation(summary = "会话列表")
    @GetMapping("/sessions")
    public Result<List<SessionVO>> sessions() {
        return Result.success(chatService.listSessions());
    }

    @Operation(summary = "提问（新建或续聊，支持多轮上下文）")
    @PostMapping("/ask")
    public Result<ChatAnswerVO> ask(@Valid @RequestBody ChatAskDTO dto,
                                    @RequestParam(defaultValue = "AI") String provider) {
        return Result.success(chatService.ask(dto, AnswerProvider.of(provider)));
    }

    @Operation(summary = "会话消息历史")
    @GetMapping("/sessions/{id}/messages")
    public Result<List<ChatMessageVO>> messages(@PathVariable Long id) {
        return Result.success(chatService.messages(id));
    }

    @Operation(summary = "重命名会话")
    @PutMapping("/sessions/{id}")
    public Result<Void> rename(@PathVariable Long id, @Valid @RequestBody SessionRenameDTO dto) {
        chatService.rename(id, dto.getTitle());
        return Result.success();
    }

    @Operation(summary = "删除会话")
    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        chatService.delete(id);
    }
}