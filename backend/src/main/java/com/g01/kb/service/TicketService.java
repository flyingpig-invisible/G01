package com.g01.kb.service;

import com.g01.kb.common.PageResult;
import com.g01.kb.dto.FeedbackDTO;
import com.g01.kb.dto.ManualAnswerDTO;
import com.g01.kb.dto.TicketQueryDTO;
import com.g01.kb.dto.TransferDTO;
import com.g01.kb.vo.FeedbackVO;
import com.g01.kb.vo.TicketDetailVO;
import com.g01.kb.vo.TicketVO;

public interface TicketService {

    PageResult<TicketVO> page(TicketQueryDTO query);

    TicketDetailVO detail(Long id);

    FeedbackVO feedback(Long id, FeedbackDTO dto);

    TicketVO transferToHuman(Long id, TransferDTO dto);

    /** 医护的转接待办：指派给我的、状态为 TRANSFER 的单据 */
    PageResult<TicketVO> transfers(TicketQueryDTO query);

    TicketVO manualAnswer(Long id, ManualAnswerDTO dto);

    TicketVO close(Long id);
}