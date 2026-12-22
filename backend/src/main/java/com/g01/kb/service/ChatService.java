package com.g01.kb.service;

import com.g01.kb.dto.ChatAskDTO;
import com.g01.kb.provider.AnswerProvider;
import com.g01.kb.vo.ChatAnswerVO;
import com.g01.kb.vo.ChatMessageVO;
import com.g01.kb.vo.SessionVO;

import java.util.List;

public interface ChatService {

    List<SessionVO> listSessions();

    ChatAnswerVO ask(ChatAskDTO dto, AnswerProvider provider);

    List<ChatMessageVO> messages(Long sessionId);

    void rename(Long sessionId, String title);

    void delete(Long sessionId);
}