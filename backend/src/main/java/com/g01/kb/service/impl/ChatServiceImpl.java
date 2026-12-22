package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g01.kb.ai.AiClient;
import com.g01.kb.ai.EmbeddingIndex;
import com.g01.kb.ai.KeywordScoreCalculator;
import com.g01.kb.common.BusinessException;
import com.g01.kb.common.ErrorCode;
import com.g01.kb.common.TicketStatus;
import com.g01.kb.common.UserContext;
import com.g01.kb.common.UserContextHolder;
import com.g01.kb.dto.ChatAskDTO;
import com.g01.kb.entity.ChronicDisease;
import com.g01.kb.entity.DocumentChunk;
import com.g01.kb.entity.KbDocument;
import com.g01.kb.entity.QaMessage;
import com.g01.kb.entity.QaSession;
import com.g01.kb.entity.QaTicket;
import com.g01.kb.mapper.ChronicDiseaseMapper;
import com.g01.kb.mapper.DocumentChunkMapper;
import com.g01.kb.mapper.KbDocumentMapper;
import com.g01.kb.mapper.QaMessageMapper;
import com.g01.kb.mapper.QaSessionMapper;
import com.g01.kb.mapper.QaTicketMapper;
import com.g01.kb.provider.AnswerProvider;
import com.g01.kb.service.ChatService;
import com.g01.kb.service.HandleRecordService;
import com.g01.kb.service.StatusLogService;
import com.g01.kb.vo.ChatAnswerVO;
import com.g01.kb.vo.ChatMessageVO;
import com.g01.kb.vo.RetrievalResultVO;
import com.g01.kb.vo.SessionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 会话式问答：保存多轮消息，提问时带上历史上下文
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final String BIZ = "TICKET";
    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final int HISTORY_ROUNDS = 6;
    private static final int TITLE_MAX = 100;

    private final QaSessionMapper qaSessionMapper;
    private final QaMessageMapper qaMessageMapper;
    private final QaTicketMapper qaTicketMapper;
    private final ChronicDiseaseMapper chronicDiseaseMapper;
    private final KbDocumentMapper kbDocumentMapper;
    private final DocumentChunkMapper documentChunkMapper;
    private final StatusLogService statusLogService;
    private final HandleRecordService handleRecordService;
    private final AiClient aiClient;
    private final EmbeddingIndex embeddingIndex;
    private final KeywordScoreCalculator keywordScoreCalculator;
    private final AiPropertiesHolder aiPropertiesHolder;
    private final ObjectMapper objectMapper;

    @Override
    public List<SessionVO> listSessions() {
        UserContext context = UserContextHolder.get();
        LambdaQueryWrapper<QaSession> wrapper = new LambdaQueryWrapper<QaSession>()
                .eq(QaSession::getStatus, 1)
                .orderByDesc(QaSession::getLastTime);
        if (!context.isAdmin() && !context.isDoctor()) {
            wrapper.eq(QaSession::getPatientId, context.getUserId());
        }
        List<QaSession> sessions = qaSessionMapper.selectList(wrapper);
        Map<Long, String> diseaseNames = diseaseNames(sessions.stream().map(QaSession::getDiseaseId).toList());
        return sessions.stream().map(s -> {
            SessionVO vo = new SessionVO();
            vo.setId(s.getId());
            vo.setTitle(s.getTitle());
            vo.setDiseaseId(s.getDiseaseId());
            vo.setDiseaseName(diseaseNames.get(s.getDiseaseId()));
            vo.setMessageCount(s.getMessageCount());
            vo.setLastTime(s.getLastTime());
            vo.setCreatedAt(s.getCreatedAt());
            return vo;
        }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatAnswerVO ask(ChatAskDTO dto, AnswerProvider provider) {
        UserContext context = UserContextHolder.get();
        QaSession session = resolveSession(dto, context);

        List<QaMessage> history = loadHistory(session.getId());

        QaTicket ticket = new QaTicket();
        ticket.setTicketNo(generateTicketNo());
        ticket.setPatientId(session.getPatientId());
        ticket.setDiseaseId(session.getDiseaseId());
        ticket.setSessionId(session.getId());
        ticket.setQuestion(dto.getQuestion());
        ticket.setStatus(TicketStatus.ASKED.name());
        ticket.setVersion(0);
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setUpdatedAt(LocalDateTime.now());
        qaTicketMapper.insert(ticket);
        statusLogService.record(BIZ, ticket.getId(), null, TicketStatus.ASKED.name(),
                context.getUserId(), "提交提问");

        QaMessage userMessage = saveMessage(session.getId(), ticket.getId(), "USER", dto.getQuestion(), null, null);

        QaMessage answerMessage;
        if (provider == AnswerProvider.MANUAL) {
            ticket.setStatus(TicketStatus.TRANSFER.name());
            ticket.setUpdatedAt(LocalDateTime.now());
            if (qaTicketMapper.updateById(ticket) == 0) {
                throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT.getCode(), "问答单据已被修改，请刷新后重试");
            }
            statusLogService.record(BIZ, ticket.getId(), TicketStatus.ASKED.name(),
                    TicketStatus.TRANSFER.name(), context.getUserId(), "转人工待作答");
            handleRecordService.record(BIZ, ticket.getId(), "TRANSFER", context.getUserId(), "人工作答模式");
            answerMessage = saveMessage(session.getId(), ticket.getId(), "ASSISTANT",
                    "已转给医护人员人工回答，请稍候。", null, TicketStatus.TRANSFER.name());
        } else {
            answerMessage = aiAnswer(session, history, ticket, dto.getQuestion());
        }

        session.setMessageCount(session.getMessageCount() == null ? 2 : session.getMessageCount() + 2);
        session.setLastTime(LocalDateTime.now());
        qaSessionMapper.updateById(session);

        ChatAnswerVO vo = new ChatAnswerVO();
        vo.setSessionId(session.getId());
        vo.setSessionTitle(session.getTitle());
        vo.setUserMessage(toVO(userMessage));
        vo.setAnswerMessage(toVO(answerMessage));
        return vo;
    }

    @Override
    public List<ChatMessageVO> messages(Long sessionId) {
        QaSession session = loadSession(sessionId);
        checkOwner(session);
        return loadHistory(sessionId).stream().map(this::toVO).toList();
    }

    @Override
    public void rename(Long sessionId, String title) {
        QaSession session = loadSession(sessionId);
        checkOwner(session);
        QaSession update = new QaSession();
        update.setId(sessionId);
        update.setTitle(title.length() > TITLE_MAX ? title.substring(0, TITLE_MAX) : title);
        qaSessionMapper.updateById(update);
    }

    @Override
    public void delete(Long sessionId) {
        QaSession session = loadSession(sessionId);
        checkOwner(session);
        QaSession update = new QaSession();
        update.setId(sessionId);
        update.setStatus(0);
        qaSessionMapper.updateById(update);
    }

    private QaMessage aiAnswer(QaSession session, List<QaMessage> history, QaTicket ticket, String question) {
        UserContext context = UserContextHolder.get();
        String searchQuery = buildSearchQuery(question, history);
        List<RetrievalResultVO> references = retrieve(searchQuery);
        if (references.isEmpty() || references.get(0).getScore() < aiPropertiesHolder.getSimilarityThreshold()) {
            List<RetrievalResultVO> withHistory = retrieve(historyAwareQuery(searchQuery, history));
            if (!withHistory.isEmpty()
                    && (references.isEmpty() || withHistory.get(0).getScore() > references.get(0).getScore())) {
                references = withHistory;
            }
        }
        List<RetrievalResultVO> hits = references.stream()
                .filter(r -> r.getScore() >= aiPropertiesHolder.getSimilarityThreshold())
                .toList();
        String evidenceJson = writeEvidence(hits);

        if (!aiClient.available()) {
            String fallback = hits.isEmpty()
                    ? "当前 AI 服务不可用，且知识库中未检索到相关依据，已为你转人工处理。"
                    : "当前 AI 服务不可用，以下是与问题最相关的资料原文：\n\n" + hits.get(0).getContent();
            return finishTicket(session, ticket, context, fallback, evidenceJson,
                    hits.isEmpty() ? TicketStatus.NO_EVIDENCE : TicketStatus.ANSWERED,
                    hits.isEmpty() ? "AI 不可用且无依据，转人工" : "AI 不可用，返回资料原文",
                    hits.isEmpty() ? "NONE" : "FOUND", hits.isEmpty() ? "NONE" : "KB");
        }

        ModelJudgement judgement;
        try {
            judgement = judge(question, history, hits);
        } catch (Exception e) {
            log.warn("AI 作答失败, ticketId={}, reason={}", ticket.getId(), e.getMessage());
            String fallback = hits.isEmpty()
                    ? "AI 服务暂时不可用，已为你转人工处理。"
                    : "AI 服务暂时不可用，以下是与问题最相关的资料原文：\n\n" + hits.get(0).getContent();
            return finishTicket(session, ticket, context, fallback, evidenceJson,
                    hits.isEmpty() ? TicketStatus.NO_EVIDENCE : TicketStatus.ANSWERED,
                    hits.isEmpty() ? "AI 失败且无依据，转人工" : "AI 失败，返回资料原文",
                    hits.isEmpty() ? "NONE" : "FOUND", hits.isEmpty() ? "NONE" : "KB");
        }

        if (judgement.insufficient()) {
            String manual = "你提供的信息和知识库资料都不足以可靠回答这个问题，已为你转人工处理。"
                    + (StringUtils.hasText(judgement.reason()) ? "\n\n原因：" + judgement.reason() : "")
                    + "\n\n你可以补充更多信息（如具体数值、病史、用药情况），或等待医护人员人工答复。";
            return finishTicket(session, ticket, context, manual, evidenceJson,
                    TicketStatus.NO_EVIDENCE, "依据不足，转人工",
                    hits.isEmpty() ? "NONE" : "FOUND", "NONE");
        }

        boolean kbHit = !hits.isEmpty();
        boolean userData = containsData(question) || !extractUserData(question, history).startsWith("（用户未提供额外数据）");
        String source = kbHit && userData ? "KB_AND_USER" : (kbHit ? "KB" : "USER_DATA");
        return finishTicket(session, ticket, context, judgement.answer(), evidenceJson,
                TicketStatus.ANSWERED, "AI 作答（" + source + "）", "FOUND", source);
    }

    private QaMessage finishTicket(QaSession session, QaTicket ticket, UserContext context, String answer,
                                   String evidenceJson, TicketStatus status, String remark,
                                   String evidenceFlag, String answerSource) {
        ticket.setAnswer(answer);
        ticket.setEvidence(evidenceJson);
        ticket.setEvidenceFlag(evidenceFlag);
        ticket.setAnswerSource(answerSource);
        ticket.setUpdatedAt(LocalDateTime.now());
        if (status == TicketStatus.ANSWERED) {
            ticket.setHandlerId(context.getUserId());
            ticket.setStatus(TicketStatus.ANSWERED.name());
            ticket.setAnsweredAt(LocalDateTime.now());
        } else {
            ticket.setStatus(TicketStatus.NO_EVIDENCE.name());
        }
        if (qaTicketMapper.updateById(ticket) == 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT.getCode(), "问答单据已被修改，请刷新后重试");
        }
        statusLogService.record(BIZ, ticket.getId(), TicketStatus.ASKED.name(), status.name(), null, remark);
        handleRecordService.record(BIZ, ticket.getId(),
                status == TicketStatus.ANSWERED ? "AI_ANSWER" : "NO_EVIDENCE", null, remark);
        return saveMessage(session.getId(), ticket.getId(), "ASSISTANT", answer, evidenceJson,
                status == TicketStatus.ANSWERED ? null : TicketStatus.NO_EVIDENCE.name());
    }

    /**
     * 把知识库片段与用户提供的信息一起交给模型，由模型统一判断是否有足够依据并作答
     */
    private ModelJudgement judge(String question, List<QaMessage> history, List<RetrievalResultVO> hits) {
        String systemPrompt = """
                你是慢性病健康科普助手。请结合以下依据回答用户问题：
                1) 知识库片段：已发布的权威科普资料；
                2) 用户提供的信息：用户在对话中给出的数据或描述；
                3) 近期对话：本次会话中之前的问答，其中标注为“医护人工答复”的内容由接诊医护人员给出，属于已确认的上下文，必须延续使用，不得与之矛盾。

                要求：
                - 涉及医学结论、数值或指南时，只能依据上述知识库片段、用户提供的信息和医护人工答复，不得编造资料中不存在的医学结论、数值或指南。
                - 若用户提供了数据（如血压、血糖记录），可以基于这些数据做描述性分析（趋势、均值、是否超标），并说明所用数值和判断标准。
                - 若上述依据都不足以支撑回答，不要猜测，直接判定为依据不足。
                - 不做诊断、不推荐具体处方药，超出范围时建议就医。
                - 输出必须是严格的 JSON，不要包含```等标记，格式如下：
                {"insufficient": true|false, "reason": "依据不足时的简要原因", "answer": "给患者的回答，Markdown 格式"}
                """;
        StringBuilder user = new StringBuilder();
        if (!history.isEmpty()) {
            user.append("近期对话：\n");
            int from = Math.max(0, history.size() - HISTORY_ROUNDS * 2);
            for (QaMessage m : history.subList(from, history.size())) {
                String speaker = "USER".equals(m.getRole()) ? "患者："
                        : ("MANUAL_ANSWER".equals(m.getExtra()) ? "医护人工答复：" : "助手：");
                user.append(speaker).append(m.getContent()).append("\n");
            }
            user.append("\n");
        }
        if (hits.isEmpty()) {
            user.append("知识库片段：（未检索到相关资料）\n\n");
        } else {
            user.append("知识库片段：\n");
            for (int i = 0; i < hits.size(); i++) {
                RetrievalResultVO ref = hits.get(i);
                user.append("【").append(i + 1).append("：").append(ref.getDocumentTitle()).append("】\n")
                        .append(ref.getContent()).append("\n");
            }
            user.append("\n");
        }
        user.append("用户提供的信息：").append(extractUserData(question, history)).append("\n\n");
        user.append("当前问题：").append(question);
        String raw = aiClient.chat(systemPrompt, user.toString());
        return parseJudgement(raw);
    }

    /**
     * 从当前问题与对话中收集用户自己提供的数据性内容
     */
    private String extractUserData(String question, List<QaMessage> history) {
        StringBuilder data = new StringBuilder();
        if (StringUtils.hasText(question) && containsData(question)) {
            data.append(question.trim()).append("\n");
        }
        int from = Math.max(0, history.size() - HISTORY_ROUNDS * 2);
        for (QaMessage m : history.subList(from, history.size())) {
            if ("USER".equals(m.getRole()) && containsData(m.getContent())) {
                data.append(m.getContent().trim()).append("\n");
            }
        }
        return data.length() == 0 ? "（用户未提供额外数据）" : data.toString().trim();
    }

    private boolean containsData(String text) {
        return text != null && text.matches("(?s).*\\d.*");
    }

    private ModelJudgement parseJudgement(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new ModelJudgement(true, "模型未返回有效内容", null);
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start >= 0 && end > start) {
            try {
                JsonNode node = objectMapper.readTree(raw.substring(start, end + 1));
                boolean insufficient = node.path("insufficient").asBoolean(false);
                String reason = node.path("reason").asText("");
                String answer = node.path("answer").asText("");
                if (insufficient) {
                    return new ModelJudgement(true, reason, null);
                }
                if (StringUtils.hasText(answer)) {
                    return new ModelJudgement(false, reason, answer);
                }
            } catch (Exception e) {
                log.warn("模型返回 JSON 解析失败，按纯文本处理");
            }
        }
        return new ModelJudgement(false, null, raw.trim());
    }

    private record ModelJudgement(boolean insufficient, String reason, String answer) {
    }
    private QaSession resolveSession(ChatAskDTO dto, UserContext context) {
        if (dto.getSessionId() != null) {
            QaSession session = loadSession(dto.getSessionId());
            checkOwner(session);
            return session;
        }
        Long diseaseId = dto.getDiseaseId();
        if (diseaseId == null) {
            throw new BusinessException("请选择疾病分类");
        }
        if (chronicDiseaseMapper.selectById(diseaseId) == null) {
            throw new BusinessException("疾病分类不存在");
        }
        QaSession session = new QaSession();
        session.setSessionNo(generateSessionNo());
        session.setPatientId(context.getUserId());
        session.setDiseaseId(diseaseId);
        session.setTitle(defaultTitle(dto.getQuestion()));
        session.setMessageCount(0);
        session.setLastTime(LocalDateTime.now());
        session.setStatus(1);
        session.setCreatedAt(LocalDateTime.now());
        qaSessionMapper.insert(session);
        return session;
    }

    private List<QaMessage> loadHistory(Long sessionId) {
        return qaMessageMapper.selectList(new LambdaQueryWrapper<QaMessage>()
                .eq(QaMessage::getSessionId, sessionId)
                .orderByAsc(QaMessage::getId));
    }

    private QaMessage saveMessage(Long sessionId, Long ticketId, String role, String content, String evidence, String extra) {
        QaMessage message = new QaMessage();
        message.setSessionId(sessionId);
        message.setTicketId(ticketId);
        message.setRole(role);
        message.setContent(content);
        message.setEvidence(evidence);
        message.setExtra(extra);
        message.setCreatedAt(LocalDateTime.now());
        qaMessageMapper.insert(message);
        return message;
    }

    private QaSession loadSession(Long sessionId) {
        QaSession session = qaSessionMapper.selectById(sessionId);
        if (session == null || session.getStatus() == null || session.getStatus() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "会话不存在");
        }
        return session;
    }

    private void checkOwner(QaSession session) {
        UserContext context = UserContextHolder.get();
        if (context.isAdmin() || context.isDoctor()) {
            return;
        }
        if (!session.getPatientId().equals(context.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private List<RetrievalResultVO> retrieve(String question) {
        if (aiClient.available() && embeddingIndex.size() > 0) {
            try {
                List<Double> vector = aiClient.embed(question);
                List<RetrievalResultVO> results = embeddingIndex.search(vector, aiPropertiesHolder.getTopK());
                if (!results.isEmpty()) {
                    return results;
                }
            } catch (Exception e) {
                log.warn("向量检索失败，降级关键词检索: {}", e.getMessage());
            }
        }
        return keywordRetrieve(question);
    }

    private List<RetrievalResultVO> keywordRetrieve(String question) {
        List<DocumentChunk> chunks = documentChunkMapper.selectList(new LambdaQueryWrapper<DocumentChunk>()
                .orderByAsc(DocumentChunk::getDocumentId, DocumentChunk::getChunkNo));
        if (chunks.isEmpty()) {
            return List.of();
        }
        Set<Long> publishedIds = kbDocumentMapper.selectList(new LambdaQueryWrapper<KbDocument>()
                        .eq(KbDocument::getStatus, "PUBLISHED"))
                .stream().map(KbDocument::getId).collect(Collectors.toSet());
        Map<Long, String> titles = publishedIds.isEmpty() ? Map.of()
                : kbDocumentMapper.selectBatchIds(publishedIds).stream()
                .collect(Collectors.toMap(KbDocument::getId, KbDocument::getTitle));
        return chunks.stream()
                .filter(c -> publishedIds.contains(c.getDocumentId()))
                .map(chunk -> {
                    double score = keywordScoreCalculator.score(question, chunk.getContent());
                    RetrievalResultVO vo = new RetrievalResultVO();
                    vo.setDocumentId(chunk.getDocumentId());
                    vo.setDocumentTitle(titles.get(chunk.getDocumentId()));
                    vo.setChunkNo(chunk.getChunkNo());
                    vo.setContent(chunk.getContent());
                    vo.setScore(score);
                    return vo;
                })
                .filter(r -> r.getScore() >= aiPropertiesHolder.getSimilarityThreshold())
                .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                .limit(aiPropertiesHolder.getTopK())
                .toList();
    }

    /**
     * 拼接历史上下文与检索片段后作答
     */
    private String generateAnswer(String question, List<QaMessage> history, List<RetrievalResultVO> references) {
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < references.size(); i++) {
            RetrievalResultVO ref = references.get(i);
            context.append("【片段").append(i + 1).append("：").append(ref.getDocumentTitle()).append("】\n")
                    .append(ref.getContent()).append("\n\n");
        }
        String systemPrompt = "你是慢性病健康科普助手。只能依据给定的资料片段回答，不得编造。"
                + "资料不足以回答时必须说明“资料不足”，并建议转人工。语言简洁、面向患者、不做诊断建议。"
                + "若用户有追问，请结合对话历史理解指代。";
        StringBuilder userPrompt = new StringBuilder();
        if (!history.isEmpty()) {
            userPrompt.append("以下是与患者的近期对话：\n");
            int from = Math.max(0, history.size() - HISTORY_ROUNDS * 2);
            for (QaMessage m : history.subList(from, history.size())) {
                userPrompt.append("USER".equals(m.getRole()) ? "患者：" : "助手：")
                        .append(m.getContent()).append("\n");
            }
            userPrompt.append("\n");
        }
        userPrompt.append("资料片段：\n").append(context)
                .append("\n当前问题：").append(question);
        return aiClient.chat(systemPrompt, userPrompt.toString());
    }

    /**
     * 追问时补全问题主体：把最近一轮用户提问拼进来，避免“那每天吃多少合适”这类指代丢失
     */
    private String buildSearchQuery(String question, List<QaMessage> history) {
        if (history.isEmpty() || !isFollowUp(question)) {
            return question;
        }
        String lastUser = null;
        String lastManualAnswer = null;
        for (int i = history.size() - 1; i >= 0 && (lastUser == null || lastManualAnswer == null); i--) {
            QaMessage m = history.get(i);
            if (lastUser == null && "USER".equals(m.getRole())) {
                lastUser = m.getContent();
            }
            if (lastManualAnswer == null && "ASSISTANT".equals(m.getRole())
                    && "MANUAL_ANSWER".equals(m.getExtra())) {
                lastManualAnswer = m.getContent();
            }
        }
        StringBuilder query = new StringBuilder();
        if (lastUser != null) {
            query.append(lastUser).append(' ');
        }
        if (lastManualAnswer != null) {
            String manual = lastManualAnswer.trim();
            query.append(manual.length() > 200 ? manual.substring(0, 200) : manual).append(' ');
        }
        return query.append(question).toString();
    }

    private String historyAwareQuery(String query, List<QaMessage> history) {
        StringBuilder sb = new StringBuilder(query);
        int from = Math.max(0, history.size() - 4);
        for (QaMessage m : history.subList(from, history.size())) {
            sb.append(" ").append(m.getContent());
        }
        return sb.toString();
    }

    private boolean isFollowUp(String question) {
        if (question == null) {
            return false;
        }
        String q = question.trim();
        if (q.length() <= 30) {
            boolean startsWithPronoun = q.startsWith("那") || q.startsWith("这") || q.startsWith("它")
                    || q.startsWith("他") || q.startsWith("那么") || q.startsWith("还有")
                    || q.startsWith("上面") || q.startsWith("刚才");
            boolean lacksSubject = !q.contains("高血压") && !q.contains("糖尿病") && !q.contains("慢阻肺")
                    && !q.contains("肾病") && !q.contains("冠心病") && !q.contains("血脂")
                    && !q.contains("痛风") && !q.contains("哮喘");
            return startsWithPronoun || lacksSubject;
        }
        return false;
    }

    private String writeEvidence(List<RetrievalResultVO> references) {
        if (references.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(references);
        } catch (Exception e) {
            return null;
        }
    }

    private ChatMessageVO toVO(QaMessage message) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setId(message.getId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setExtra(message.getExtra());
        vo.setTicketId(message.getTicketId());
        vo.setCreatedAt(message.getCreatedAt());
        if (StringUtils.hasText(message.getEvidence())) {
            try {
                vo.setReferences(objectMapper.readValue(message.getEvidence(), new TypeReference<List<RetrievalResultVO>>() {
                }));
            } catch (Exception e) {
                vo.setReferences(Collections.emptyList());
            }
        }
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

    private String defaultTitle(String question) {
        String q = question == null ? "" : question.trim().replaceAll("\\s+", " ");
        return q.length() > 24 ? q.substring(0, 24) : (q.isEmpty() ? "新对话" : q);
    }

    private String generateSessionNo() {
        return "S" + LocalDateTime.now().format(NO_FORMAT) + ThreadLocalRandom.current().nextInt(1000, 9999);
    }

    private String generateTicketNo() {
        return "QA" + LocalDateTime.now().format(NO_FORMAT) + ThreadLocalRandom.current().nextInt(1000, 9999);
    }
}