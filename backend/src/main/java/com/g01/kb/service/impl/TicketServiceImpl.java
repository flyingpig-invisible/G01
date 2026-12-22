package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.g01.kb.common.BusinessException;
import com.g01.kb.common.ErrorCode;
import com.g01.kb.common.PageResult;
import com.g01.kb.common.TicketStatus;
import com.g01.kb.common.UserContext;
import com.g01.kb.common.UserContextHolder;
import com.g01.kb.dto.FeedbackDTO;
import com.g01.kb.dto.ManualAnswerDTO;
import com.g01.kb.dto.TicketQueryDTO;
import com.g01.kb.dto.TransferDTO;
import com.g01.kb.entity.ChronicDisease;
import com.g01.kb.entity.QaFeedback;
import com.g01.kb.entity.QaMessage;
import com.g01.kb.entity.QaTicket;
import com.g01.kb.entity.SysUser;
import com.g01.kb.mapper.ChronicDiseaseMapper;
import com.g01.kb.mapper.QaFeedbackMapper;
import com.g01.kb.mapper.QaMessageMapper;
import com.g01.kb.mapper.QaTicketMapper;
import com.g01.kb.mapper.SysUserMapper;
import com.g01.kb.service.HandleRecordService;
import com.g01.kb.service.StatusLogService;
import com.g01.kb.service.TicketService;
import com.g01.kb.vo.ChatMessageVO;
import com.g01.kb.vo.FeedbackVO;
import com.g01.kb.vo.TicketDetailVO;
import com.g01.kb.vo.TicketVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 问答单据：反馈 -> 转人工（可指定医生）-> 人工作答 -> 关闭
 * 提问与 AI 作答统一由 {@link ChatServiceImpl} 完成，本服务只负责单据后续流转
 */
@Service
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {

    private static final String BIZ = "TICKET";
    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final QaTicketMapper qaTicketMapper;
    private final QaFeedbackMapper qaFeedbackMapper;
    private final QaMessageMapper qaMessageMapper;
    private final ChronicDiseaseMapper chronicDiseaseMapper;
    private final SysUserMapper sysUserMapper;
    private final StatusLogService statusLogService;
    private final HandleRecordService handleRecordService;

    @Override
    public PageResult<TicketVO> page(TicketQueryDTO query) {
        UserContext context = UserContextHolder.get();
        LambdaQueryWrapper<QaTicket> wrapper = new LambdaQueryWrapper<QaTicket>()
                .eq(StringUtils.hasText(query.getStatus()), QaTicket::getStatus, query.getStatus())
                .eq(query.getDiseaseId() != null, QaTicket::getDiseaseId, query.getDiseaseId())
                .like(StringUtils.hasText(query.getKeyword()), QaTicket::getQuestion, query.getKeyword())
                .orderByDesc(QaTicket::getId);
        if (context.isPatient()) {
            wrapper.eq(QaTicket::getPatientId, context.getUserId());
        }
        return pageOf(query, wrapper);
    }

    /**
     * 统一分页装配：补齐疾病名、人名与医生科室
     */
    private PageResult<TicketVO> pageOf(TicketQueryDTO query, LambdaQueryWrapper<QaTicket> wrapper) {
        Page<QaTicket> page = qaTicketMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<Long> diseaseIds = page.getRecords().stream().map(QaTicket::getDiseaseId).toList();
        List<Long> userIds = page.getRecords().stream()
                .flatMap(t -> java.util.stream.Stream.of(t.getPatientId(), t.getHandlerId(), t.getDoctorId()))
                .toList();
        Map<Long, String> diseaseNames = diseaseNames(diseaseIds);
        Map<Long, String> userNames = userNames(userIds);
        List<TicketVO> records = page.getRecords().stream()
                .map(t -> toVO(t, diseaseNames, userNames))
                .toList();
        fillDoctorDepartments(records);
        return new PageResult<>(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 批量补医生科室，避免逐条查询
     */
    private void fillDoctorDepartments(List<TicketVO> records) {
        List<Long> doctorIds = records.stream().map(TicketVO::getDoctorId)
                .filter(Objects::nonNull).distinct().toList();
        if (doctorIds.isEmpty()) {
            return;
        }
        Map<Long, String> departments = sysUserMapper.selectBatchIds(doctorIds).stream()
                .filter(u -> StringUtils.hasText(u.getDepartment()))
                .collect(Collectors.toMap(SysUser::getId, SysUser::getDepartment, (a, b) -> a));
        records.forEach(vo -> vo.setDoctorDepartment(departments.get(vo.getDoctorId())));
    }

    @Override
    public TicketDetailVO detail(Long id) {
        UserContext context = UserContextHolder.get();
        QaTicket ticket = loadAndCheck(id, context);
        TicketDetailVO vo = new TicketDetailVO();
        vo.setId(ticket.getId());
        vo.setTicketNo(ticket.getTicketNo());
        vo.setQuestion(ticket.getQuestion());
        vo.setAnswer(ticket.getAnswer());
        vo.setStatus(ticket.getStatus());
        vo.setEvidence(ticket.getEvidence());
        vo.setEvidenceFlag(ticket.getEvidenceFlag());
        vo.setAnswerSource(ticket.getAnswerSource());
        vo.setAnsweredAt(ticket.getAnsweredAt());
        vo.setCreatedAt(ticket.getCreatedAt());
        ChronicDisease disease = chronicDiseaseMapper.selectById(ticket.getDiseaseId());
        vo.setDiseaseName(disease == null ? null : disease.getDiseaseName());
        SysUser patient = sysUserMapper.selectById(ticket.getPatientId());
        vo.setPatientName(patient == null ? null : patient.getRealName());
        if (ticket.getHandlerId() != null) {
            SysUser handler = sysUserMapper.selectById(ticket.getHandlerId());
            vo.setHandlerName(handler == null ? null : handler.getRealName());
        }
        if (ticket.getDoctorId() != null) {
            SysUser doctor = sysUserMapper.selectById(ticket.getDoctorId());
            if (doctor != null) {
                vo.setDoctorId(doctor.getId());
                vo.setDoctorName(doctor.getRealName());
                vo.setDoctorDepartment(doctor.getDepartment());
            }
        }
        vo.setContextMessages(loadContextMessages(ticket.getSessionId()));
        vo.setHandleRecords(handleRecordService.listByBiz(BIZ, id));
        vo.setStatusLogs(statusLogService.listByBiz(BIZ, id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeedbackVO feedback(Long id, FeedbackDTO dto) {
        UserContext context = UserContextHolder.get();
        QaTicket ticket = loadAndCheck(id, context);
        if (!ticket.getPatientId().equals(context.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        if (!TicketStatus.ANSWERED.name().equals(ticket.getStatus())
                && !TicketStatus.NO_EVIDENCE.name().equals(ticket.getStatus())) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(),
                    "当前状态 " + ticket.getStatus() + " 不支持反馈");
        }
        Long exists = qaFeedbackMapper.selectCount(new LambdaQueryWrapper<QaFeedback>()
                .eq(QaFeedback::getTicketId, id));
        if (exists != null && exists > 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT.getCode(), "该问答已反馈过，请勿重复提交");
        }
        QaFeedback feedback = new QaFeedback();
        feedback.setTicketId(id);
        feedback.setPatientId(context.getUserId());
        feedback.setSatisfaction(dto.getSatisfaction());
        feedback.setUseful(dto.getUseful());
        feedback.setComment(dto.getComment());
        feedback.setCreatedAt(LocalDateTime.now());
        qaFeedbackMapper.insert(feedback);

        String from = ticket.getStatus();
        ticket.setStatus(TicketStatus.FEEDBACK.name());
        ticket.setUpdatedAt(LocalDateTime.now());
        updateTicketOrThrow(ticket);
        statusLogService.record(BIZ, id, from, TicketStatus.FEEDBACK.name(), context.getUserId(),
                "满意度 " + dto.getSatisfaction());
        handleRecordService.record(BIZ, id, "FEEDBACK", context.getUserId(), dto.getComment());

        FeedbackVO vo = new FeedbackVO();
        vo.setId(feedback.getId());
        vo.setTicketId(id);
        vo.setSatisfaction(dto.getSatisfaction());
        vo.setUseful(dto.getUseful());
        vo.setComment(dto.getComment());
        vo.setCreatedAt(feedback.getCreatedAt());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVO transferToHuman(Long id, TransferDTO dto) {
        UserContext context = UserContextHolder.get();
        QaTicket ticket = loadAndCheck(id, context);
        String from = ticket.getStatus();
        if (!TicketStatus.ANSWERED.name().equals(from) && !TicketStatus.NO_EVIDENCE.name().equals(from)) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(),
                    "当前状态 " + from + " 不支持转人工");
        }
        // 患者可指定一位医生：校验角色与启用状态，避免指到患者或已停用账号
        String remark = "申请转人工";
        if (dto != null && dto.getDoctorId() != null) {
            SysUser doctor = sysUserMapper.selectById(dto.getDoctorId());
            if (doctor == null || !"DOCTOR".equals(doctor.getRoleCode())
                    || doctor.getStatus() == null || doctor.getStatus() != 1) {
                throw new BusinessException(ErrorCode.PARAM_ERROR.getCode(), "所选医生不可用");
            }
            ticket.setDoctorId(doctor.getId());
            remark = "转人工 → " + doctor.getRealName()
                    + (StringUtils.hasText(doctor.getDepartment()) ? "（" + doctor.getDepartment() + "）" : "");
        }
        ticket.setStatus(TicketStatus.TRANSFER.name());
        ticket.setUpdatedAt(LocalDateTime.now());
        updateTicketOrThrow(ticket);
        statusLogService.record(BIZ, id, from, TicketStatus.TRANSFER.name(), context.getUserId(), remark);
        handleRecordService.record(BIZ, id, "TRANSFER", context.getUserId(), remark);
        markMessageTransfer(ticket);
        return briefVO(ticket);
    }

    @Override
    public PageResult<TicketVO> transfers(TicketQueryDTO query) {
        UserContext context = UserContextHolder.get();
        if (!context.isDoctor() && !context.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        LambdaQueryWrapper<QaTicket> wrapper = new LambdaQueryWrapper<QaTicket>()
                .eq(QaTicket::getStatus, TicketStatus.TRANSFER.name())
                // 医生只看指派给自己的；管理员可查看全部待办
                .eq(!context.isAdmin(), QaTicket::getDoctorId, context.getUserId())
                .orderByDesc(QaTicket::getUpdatedAt)
                .orderByDesc(QaTicket::getId);
        return pageOf(query, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVO manualAnswer(Long id, ManualAnswerDTO dto) {
        UserContext context = UserContextHolder.get();
        if (!context.isDoctor() && !context.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        QaTicket ticket = loadAndCheck(id, context);
        // 已指派接诊医生的，仅指定医生本人可作答（管理员保留兜底权限）
        if (!context.isAdmin() && ticket.getDoctorId() != null
                && !ticket.getDoctorId().equals(context.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "该问题已指派给其他医生，仅指定医生可作答");
        }
        String from = ticket.getStatus();
        if (!TicketStatus.NO_EVIDENCE.name().equals(from) && !TicketStatus.TRANSFER.name().equals(from)) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(),
                    "当前状态 " + from + " 不支持人工作答");
        }
        ticket.setAnswer(dto.getAnswer());
        ticket.setHandlerId(context.getUserId());
        // 未指派时，作答医生即为实际接手人
        if (ticket.getDoctorId() == null) {
            ticket.setDoctorId(context.getUserId());
        }
        ticket.setAnswerSource("MANUAL");
        ticket.setStatus(TicketStatus.ANSWERED.name());
        ticket.setAnsweredAt(LocalDateTime.now());
        ticket.setUpdatedAt(LocalDateTime.now());
        updateTicketOrThrow(ticket);
        statusLogService.record(BIZ, id, from, TicketStatus.ANSWERED.name(), context.getUserId(),
                Objects.requireNonNullElse(dto.getRemark(), "人工作答"));
        handleRecordService.record(BIZ, id, "MANUAL_ANSWER", context.getUserId(), dto.getRemark());
        appendManualAnswerMessage(ticket, dto.getAnswer());
        return briefVO(ticket);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVO close(Long id) {
        UserContext context = UserContextHolder.get();
        QaTicket ticket = loadAndCheck(id, context);
        String from = ticket.getStatus();
        if (!TicketStatus.FEEDBACK.name().equals(from) && !TicketStatus.ANSWERED.name().equals(from)) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(),
                    "当前状态 " + from + " 不支持关闭");
        }
        ticket.setStatus(TicketStatus.CLOSED.name());
        ticket.setUpdatedAt(LocalDateTime.now());
        updateTicketOrThrow(ticket);
        statusLogService.record(BIZ, id, from, TicketStatus.CLOSED.name(), context.getUserId(), "关闭工单");
        handleRecordService.record(BIZ, id, "CLOSE", context.getUserId(), "关闭");
        return briefVO(ticket);
    }

    /**
     * 转人工后同步会话里该回答气泡的标记，
     * 患者回到会话时看到的就不再是「未检索到依据」，而是已转人工
     */
    private void markMessageTransfer(QaTicket ticket) {
        if (ticket.getSessionId() == null) {
            return;
        }
        QaMessage message = qaMessageMapper.selectOne(new LambdaQueryWrapper<QaMessage>()
                .eq(QaMessage::getTicketId, ticket.getId())
                .eq(QaMessage::getRole, "ASSISTANT")
                .last("LIMIT 1"));
        if (message != null) {
            message.setExtra("TRANSFER");
            qaMessageMapper.updateById(message);
        }
    }

    /**
     * 人工作答后，把回答同步成会话里的一条助手消息
     */
    private void appendManualAnswerMessage(QaTicket ticket, String answer) {
        if (ticket.getSessionId() == null) {
            return;
        }
        QaMessage existing = qaMessageMapper.selectOne(new LambdaQueryWrapper<QaMessage>()
                .eq(QaMessage::getTicketId, ticket.getId())
                .eq(QaMessage::getRole, "ASSISTANT")
                .last("LIMIT 1"));
        if (existing != null) {
            existing.setContent(answer);
            existing.setExtra("MANUAL_ANSWER");
            qaMessageMapper.updateById(existing);
            return;
        }
        QaMessage message = new QaMessage();
        message.setSessionId(ticket.getSessionId());
        message.setTicketId(ticket.getId());
        message.setRole("ASSISTANT");
        message.setContent(answer);
        message.setExtra("MANUAL_ANSWER");
        message.setCreatedAt(LocalDateTime.now());
        qaMessageMapper.insert(message);
    }

    /**
     * 该单据所属会话的完整上下文（医生作答时查看整段对话）
     */
    private List<ChatMessageVO> loadContextMessages(Long sessionId) {
        if (sessionId == null) {
            return List.of();
        }
        return qaMessageMapper.selectList(new LambdaQueryWrapper<QaMessage>()
                        .eq(QaMessage::getSessionId, sessionId)
                        .orderByAsc(QaMessage::getId))
                .stream()
                .map(m -> {
                    ChatMessageVO vo = new ChatMessageVO();
                    vo.setId(m.getId());
                    vo.setRole(m.getRole());
                    vo.setContent(m.getContent());
                    vo.setExtra(m.getExtra());
                    vo.setTicketId(m.getTicketId());
                    vo.setCreatedAt(m.getCreatedAt());
                    return vo;
                })
                .toList();
    }

    /**
     * 乐观锁更新：QaTicket 带 @Version，版本不一致时 updateById 返回 0 行，
     * 说明单据已被他人修改（并发抢占/重复提交），抛业务异常提示刷新重试
     */
    private void updateTicketOrThrow(QaTicket ticket) {
        if (qaTicketMapper.updateById(ticket) == 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT.getCode(), "问答单据已被他人修改，请刷新后重试");
        }
    }

    private QaTicket loadAndCheck(Long id, UserContext context) {
        QaTicket ticket = qaTicketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "问答不存在");
        }
        if (context.isPatient() && !ticket.getPatientId().equals(context.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return ticket;
    }

    private String generateTicketNo() {
        return "QA" + LocalDateTime.now().format(NO_FORMAT) + ThreadLocalRandom.current().nextInt(1000, 9999);
    }

    private TicketVO briefVO(QaTicket ticket) {
        Map<Long, String> diseaseNames = diseaseNames(List.of(ticket.getDiseaseId()));
        Map<Long, String> userNames = userNames(java.util.stream.Stream.of(
                ticket.getPatientId(), ticket.getHandlerId(), ticket.getDoctorId()).toList());
        TicketVO vo = toVO(ticket, diseaseNames, userNames);
        fillDoctorDepartments(List.of(vo));
        return vo;
    }

    private TicketVO toVO(QaTicket ticket, Map<Long, String> diseaseNames, Map<Long, String> userNames) {
        TicketVO vo = new TicketVO();
        vo.setId(ticket.getId());
        vo.setTicketNo(ticket.getTicketNo());
        vo.setPatientId(ticket.getPatientId());
        vo.setPatientName(userNames.get(ticket.getPatientId()));
        vo.setDiseaseName(diseaseNames.get(ticket.getDiseaseId()));
        vo.setQuestion(ticket.getQuestion());
        vo.setAnswer(ticket.getAnswer());
        vo.setStatus(ticket.getStatus());
        vo.setEvidence(ticket.getEvidence());
        vo.setEvidenceFlag(ticket.getEvidenceFlag());
        vo.setAnswerSource(ticket.getAnswerSource());
        vo.setHandlerName(ticket.getHandlerId() == null ? null : userNames.get(ticket.getHandlerId()));
        vo.setDoctorId(ticket.getDoctorId());
        vo.setDoctorName(ticket.getDoctorId() == null ? null : userNames.get(ticket.getDoctorId()));
        vo.setAnsweredAt(ticket.getAnsweredAt());
        vo.setCreatedAt(ticket.getCreatedAt());
        return vo;
    }

    private Map<Long, String> diseaseNames(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return chronicDiseaseMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(ChronicDisease::getId, ChronicDisease::getDiseaseName));
    }

    private Map<Long, String> userNames(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return sysUserMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName));
    }
}