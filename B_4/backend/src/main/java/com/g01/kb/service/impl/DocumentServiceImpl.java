package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g01.kb.ai.AiClient;
import com.g01.kb.ai.AiProperties;
import com.g01.kb.ai.EmbeddingIndex;
import com.g01.kb.common.BusinessException;
import com.g01.kb.common.DocumentStatus;
import com.g01.kb.common.ErrorCode;
import com.g01.kb.common.PageResult;
import com.g01.kb.common.UserContext;
import com.g01.kb.common.UserContextHolder;
import com.g01.kb.dto.DocumentCreateDTO;
import com.g01.kb.dto.DocumentQueryDTO;
import com.g01.kb.dto.StatusActionDTO;
import com.g01.kb.entity.ChronicDisease;
import com.g01.kb.entity.DocumentChunk;
import com.g01.kb.entity.KbDocument;
import com.g01.kb.entity.SysUser;
import com.g01.kb.mapper.ChronicDiseaseMapper;
import com.g01.kb.mapper.DocumentChunkMapper;
import com.g01.kb.mapper.KbDocumentMapper;
import com.g01.kb.mapper.SysUserMapper;
import com.g01.kb.service.DocumentService;
import com.g01.kb.service.HandleRecordService;
import com.g01.kb.service.StatusLogService;
import com.g01.kb.storage.DocumentTextExtractor;
import com.g01.kb.storage.FileStorageService;
import com.g01.kb.vo.DocumentDetailVO;
import com.g01.kb.vo.DocumentVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资料管理：上传本地文件 -> 待审核 -> 发布 / 驳回 -> 下线。
 * 原始文件保存在本地目录，数据库只保存元数据；发布时抽取文本、切片并建立向量索引。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements DocumentService {

    private static final String BIZ = "DOCUMENT";
    private static final int CHUNK_SIZE = 200;

    private final KbDocumentMapper kbDocumentMapper;
    private final DocumentChunkMapper documentChunkMapper;
    private final ChronicDiseaseMapper chronicDiseaseMapper;
    private final SysUserMapper sysUserMapper;
    private final StatusLogService statusLogService;
    private final HandleRecordService handleRecordService;
    private final AiClient aiClient;
    private final AiProperties aiProperties;
    private final EmbeddingIndex embeddingIndex;
    private final FileStorageService fileStorageService;
    private final DocumentTextExtractor textExtractor;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentVO create(DocumentCreateDTO dto, MultipartFile file) {
        UserContext context = UserContextHolder.get();
        if (!context.isDoctor() && !context.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        if (chronicDiseaseMapper.selectById(dto.getDiseaseId()) == null) {
            throw new BusinessException("疾病分类不存在");
        }
        // 先算内容哈希查重，重复文件不落盘直接拒绝
        String fileHash = fileStorageService.sha256(file);
        KbDocument existing = kbDocumentMapper.selectOne(new LambdaQueryWrapper<KbDocument>()
                .eq(KbDocument::getFileHash, fileHash)
                .last("LIMIT 1"));
        if (existing != null) {
            log.info("重复资料被拒绝, hash={}, existingId={}, uploader={}", fileHash, existing.getId(), context.getUserId());
            throw new BusinessException(ErrorCode.DUPLICATE_DOCUMENT.getCode(),
                    "该文件已上传过（资料 #" + existing.getId() + "：" + existing.getTitle() + "），请勿重复提交");
        }

        FileStorageService.StoredFile stored = fileStorageService.store(file);

        KbDocument document = new KbDocument();
        document.setDiseaseId(dto.getDiseaseId());
        document.setTitle(dto.getTitle());
        document.setSource(dto.getSource());
        document.setFilePath(stored.relativePath());
        document.setFileName(stored.originalName());
        document.setFileSize(stored.size());
        document.setFileHash(fileHash);
        document.setUploaderId(context.getUserId());
        document.setStatus(DocumentStatus.DRAFT.name());
        document.setVersion(0);
        document.setCreatedAt(LocalDateTime.now());
        document.setUpdatedAt(LocalDateTime.now());
        try {
            kbDocumentMapper.insert(document);
        } catch (DuplicateKeyException e) {
            // 并发上传同一文件时由唯一索引兜底，清理已落盘的文件后按重复提交处理
            fileStorageService.delete(stored.relativePath());
            log.warn("并发上传同一文件被唯一索引拦截, hash={}", fileHash);
            throw new BusinessException(ErrorCode.DUPLICATE_DOCUMENT.getCode(), "该文件已上传过，请勿重复提交");
        }

        statusLogService.record(BIZ, document.getId(), null, DocumentStatus.DRAFT.name(), context.getUserId(),
                "上传文件 " + stored.originalName());
        handleRecordService.record(BIZ, document.getId(), "CREATE", context.getUserId(), "上传资料");
        log.info("资料创建成功, documentId={}, file={}", document.getId(), stored.relativePath());
        return toVO(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        UserContext context = UserContextHolder.get();
        KbDocument document = kbDocumentMapper.selectById(id);
        if (document == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "资料不存在");
        }
        if (context.isPatient()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // 医生只能删自己上传的资料
        if (context.isDoctor() && !Objects.equals(document.getUploaderId(), context.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // 已发布资料必须先下线，避免删掉正在回答问题的依据
        if (DocumentStatus.PUBLISHED.name().equals(document.getStatus())) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(),
                    "资料已发布，请先下线后再删除");
        }
        // 先摘索引，再删数据，最后删文件
        embeddingIndex.removeByDocument(id);
        documentChunkMapper.delete(new LambdaQueryWrapper<DocumentChunk>()
                .eq(DocumentChunk::getDocumentId, id));
        kbDocumentMapper.deleteById(id);
        fileStorageService.delete(document.getFilePath());
        handleRecordService.record(BIZ, id, "DELETE", context.getUserId(), "删除资料：" + document.getTitle());
        log.info("资料已删除, documentId={}, title={}, operator={}", id, document.getTitle(), context.getUserId());
    }
    @Override
    public PageResult<DocumentVO> page(DocumentQueryDTO query) {
        UserContext context = UserContextHolder.get();
        LambdaQueryWrapper<KbDocument> wrapper = new LambdaQueryWrapper<KbDocument>()
                .eq(query.getDiseaseId() != null, KbDocument::getDiseaseId, query.getDiseaseId())
                .eq(StringUtils.hasText(query.getStatus()), KbDocument::getStatus, query.getStatus())
                .like(StringUtils.hasText(query.getKeyword()), KbDocument::getTitle, query.getKeyword())
                .orderByDesc(KbDocument::getId);
        if (context.isPatient()) {
            wrapper.eq(KbDocument::getStatus, DocumentStatus.PUBLISHED.name());
        } else if (context.isDoctor()) {
            wrapper.eq(KbDocument::getUploaderId, context.getUserId());
        }
        Page<KbDocument> page = kbDocumentMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Map<Long, String> diseaseNames = diseaseNames(page.getRecords().stream().map(KbDocument::getDiseaseId).toList());
        Map<Long, String> userNames = userNames(page.getRecords().stream().map(KbDocument::getUploaderId).toList());
        List<DocumentVO> records = page.getRecords().stream()
                .map(d -> toVO(d, diseaseNames, userNames))
                .toList();
        return new PageResult<>(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    @Override
    public DocumentDetailVO detail(Long id) {
        UserContext context = UserContextHolder.get();
        KbDocument document = kbDocumentMapper.selectById(id);
        if (document == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "资料不存在");
        }
        if (context.isPatient() && !DocumentStatus.PUBLISHED.name().equals(document.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        DocumentDetailVO vo = new DocumentDetailVO();
        vo.setId(document.getId());
        vo.setDiseaseId(document.getDiseaseId());
        vo.setTitle(document.getTitle());
        vo.setFileName(document.getFileName());
        vo.setFileSize(document.getFileSize());
        vo.setContentType(contentTypeOf(document.getFileName()));
        vo.setSource(document.getSource());
        vo.setStatus(document.getStatus());
        vo.setRejectReason(document.getRejectReason());
        vo.setPublishedAt(document.getPublishedAt());
        vo.setCreatedAt(document.getCreatedAt());
        ChronicDisease disease = chronicDiseaseMapper.selectById(document.getDiseaseId());
        vo.setDiseaseName(disease == null ? null : disease.getDiseaseName());
        SysUser uploader = sysUserMapper.selectById(document.getUploaderId());
        vo.setUploaderName(uploader == null ? null : uploader.getRealName());

        List<DocumentChunk> chunks = documentChunkMapper.selectList(new LambdaQueryWrapper<DocumentChunk>()
                .eq(DocumentChunk::getDocumentId, id)
                .orderByAsc(DocumentChunk::getChunkNo));
        vo.setChunkCount(chunks.size());
        if (chunks.isEmpty() && StringUtils.hasText(document.getFilePath())) {
            File file = fileStorageService.resolve(document.getFilePath()).toFile();
            if (file.isFile()) {
                try {
                    vo.setContent(textExtractor.extract(file));
                } catch (Exception e) {
                    vo.setContent("文件读取失败：" + e.getMessage());
                }
            }
        } else {
            vo.setContent(chunks.stream().map(DocumentChunk::getContent).collect(Collectors.joining("\n\n")));
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, StatusActionDTO action) {
        UserContext context = UserContextHolder.get();
        KbDocument document = kbDocumentMapper.selectById(id);
        if (document == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "资料不存在");
        }
        String from = document.getStatus();
        String to = action.getToStatus();
        checkPermission(context, document, from, to);
        if (!isLegal(from, to)) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(),
                    "资料状态不允许从 " + from + " 流转到 " + to);
        }
        if (DocumentStatus.REJECTED.name().equals(to) && !StringUtils.hasText(action.getRemark())) {
            throw new BusinessException("驳回必须填写原因");
        }

        KbDocument update = new KbDocument();
        update.setId(id);
        update.setStatus(to);
        update.setVersion(document.getVersion());
        update.setUpdatedAt(LocalDateTime.now());
        if (DocumentStatus.PUBLISHED.name().equals(to)) {
            update.setPublishedAt(LocalDateTime.now());
            update.setRejectReason(null);
        }
        if (DocumentStatus.REJECTED.name().equals(to)) {
            update.setRejectReason(action.getRemark());
        }
        // 先做乐观锁条件更新（version 不符返回 0 行），再动内存索引：
        // 避免「索引已改、数据库回滚」的不一致；发布失败时索引还在 catch 中清除
        int rows = kbDocumentMapper.updateById(update);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT.getCode(), "资料已被他人修改，请刷新后重试");
        }

        // 数据库已更新成功；注册回滚补偿后，再改内存索引（发布建立索引 / 下线、驳回摘除索引）
        registerIndexCompensation(id, DocumentStatus.PUBLISHED.name().equals(from));
        if (DocumentStatus.PUBLISHED.name().equals(to)) {
            try {
                indexDocument(document);
            } catch (RuntimeException e) {
                embeddingIndex.removeByDocument(id);
                throw e;
            }
        }

        statusLogService.record(BIZ, id, from, to, context.getUserId(), action.getRemark());
        handleRecordService.record(BIZ, id, to, context.getUserId(), action.getRemark());
        if (DocumentStatus.OFFLINE.name().equals(to) || DocumentStatus.REJECTED.name().equals(to)) {
            embeddingIndex.removeByDocument(id);
        }
        log.info("资料状态流转, documentId={}, {} -> {}, operator={}", id, from, to, context.getUserId());
    }

    /**
     * 事务回滚补偿内存向量索引：回滚完成后把索引恢复成数据库已提交状态对应的视图。
     * 发布/下线都要写切片表与内存索引，二者与数据库状态必须一致。
     * - 回滚前资料已发布：依据切片表向量恢复索引（只读库，不再写库）
     * - 回滚前资料未发布：移除该资料索引
     */
    private void registerIndexCompensation(Long documentId, boolean wasPublished) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    if (wasPublished) {
                        restoreIndexFromChunks(documentId);
                    } else {
                        embeddingIndex.removeByDocument(documentId);
                    }
                } catch (Exception e) {
                    log.warn("向量索引回滚补偿失败, documentId={}, reason={}", documentId, e.getMessage());
                }
            }
        });
    }

    /**
     * 仅依据切片表中的向量恢复内存索引（不写数据库，用于回滚补偿）
     */
    private void restoreIndexFromChunks(Long documentId) {
        KbDocument document = kbDocumentMapper.selectById(documentId);
        if (document == null) {
            embeddingIndex.removeByDocument(documentId);
            return;
        }
        List<DocumentChunk> chunks = documentChunkMapper.selectList(new LambdaQueryWrapper<DocumentChunk>()
                .eq(DocumentChunk::getDocumentId, documentId)
                .orderByAsc(DocumentChunk::getChunkNo));
        if (chunks.isEmpty()) {
            embeddingIndex.removeByDocument(documentId);
            return;
        }
        boolean hasVector = chunks.stream().allMatch(c -> StringUtils.hasText(c.getEmbedding())
                && Objects.equals(aiProperties.getEmbeddingModel(), c.getEmbeddingModel()));
        if (!hasVector) {
            log.warn("切片缺少可复用向量，跳过索引补偿, documentId={}", documentId);
            return;
        }
        List<EmbeddingIndex.ChunkVector> indexChunks = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            indexChunks.add(new EmbeddingIndex.ChunkVector(chunk.getChunkNo(), document.getTitle(),
                    chunk.getContent(), readVector(chunk.getEmbedding())));
        }
        embeddingIndex.replaceDocument(documentId, indexChunks);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rebuildIndex() {
        List<KbDocument> published = kbDocumentMapper.selectList(new LambdaQueryWrapper<KbDocument>()
                .eq(KbDocument::getStatus, DocumentStatus.PUBLISHED.name()));
        for (KbDocument document : published) {
            try {
                restoreIndex(document);
            } catch (Exception e) {
                log.warn("资料索引恢复失败, documentId={}, reason={}", document.getId(), e.getMessage());
            }
        }
        log.info("向量索引重建完成, 文档数={}, 片段数={}", published.size(), embeddingIndex.size());
    }

    /**
     * 发布：读取本地文件 -> 抽取文本 -> 切片 -> 向量化 -> 写切片表与内存索引
     */
    private void indexDocument(KbDocument document) {
        List<String> chunks = split(loadText(document));
        if (chunks.isEmpty()) {
            throw new BusinessException("文件内容为空或无有效文本，无法发布");
        }
        documentChunkMapper.delete(new LambdaQueryWrapper<DocumentChunk>()
                .eq(DocumentChunk::getDocumentId, document.getId()));

        List<List<Double>> vectors = null;
        if (aiClient.available()) {
            try {
                vectors = aiClient.embedBatch(chunks.stream()
                        .map(c -> document.getTitle() + "\n" + c)
                        .toList());
            } catch (Exception e) {
                log.warn("资料向量化失败，仅保留切片文本, documentId={}, reason={}", document.getId(), e.getMessage());
            }
        }

        List<EmbeddingIndex.ChunkVector> indexChunks = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            List<Double> vector = vectors != null && i < vectors.size() ? vectors.get(i) : null;
            DocumentChunk chunk = new DocumentChunk();
            chunk.setDocumentId(document.getId());
            chunk.setChunkNo(i);
            chunk.setContent(chunks.get(i));
            chunk.setEmbedding(writeVector(vector));
            chunk.setEmbeddingModel(vector == null ? null : aiProperties.getEmbeddingModel());
            chunk.setCreatedAt(LocalDateTime.now());
            documentChunkMapper.insert(chunk);
            if (vector != null) {
                indexChunks.add(new EmbeddingIndex.ChunkVector(i, document.getTitle(), chunks.get(i), vector));
            }
        }
        embeddingIndex.replaceDocument(document.getId(), indexChunks);
        log.info("资料切片完成, documentId={}, chunks={}, vectorized={}",
                document.getId(), chunks.size(), indexChunks.size());
    }

    /**
     * 服务启动或手动重建：优先用切片表里的向量恢复，缺失时重新解析本地文件
     */
    private void restoreIndex(KbDocument document) {
        List<DocumentChunk> chunks = documentChunkMapper.selectList(new LambdaQueryWrapper<DocumentChunk>()
                .eq(DocumentChunk::getDocumentId, document.getId())
                .orderByAsc(DocumentChunk::getChunkNo));
        boolean hasVector = !chunks.isEmpty() && chunks.stream().allMatch(c ->
                StringUtils.hasText(c.getEmbedding())
                        && Objects.equals(aiProperties.getEmbeddingModel(), c.getEmbeddingModel()));
        if (!hasVector) {
            indexDocument(document);
            return;
        }
        List<EmbeddingIndex.ChunkVector> indexChunks = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            indexChunks.add(new EmbeddingIndex.ChunkVector(chunk.getChunkNo(), document.getTitle(),
                    chunk.getContent(), objectMapper.convertValue(readVector(chunk.getEmbedding()),
                            new com.fasterxml.jackson.core.type.TypeReference<List<Double>>() {
                            })));
        }
        embeddingIndex.replaceDocument(document.getId(), indexChunks);
    }

    private String loadText(KbDocument document) {
        if (!StringUtils.hasText(document.getFilePath())) {
            throw new BusinessException("资料缺少文件，无法发布");
        }
        File file = fileStorageService.resolve(document.getFilePath()).toFile();
        if (!file.isFile()) {
            throw new BusinessException("本地文件不存在：" + document.getFilePath());
        }
        return textExtractor.extract(file);
    }

    private List<Double> readVector(String json) {
        try {
            return objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<List<Double>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private String writeVector(List<Double> vector) {
        if (vector == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(vector);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> split(String content) {
        List<String> chunks = new ArrayList<>();
        if (!StringUtils.hasText(content)) {
            return chunks;
        }
        for (String paragraph : content.replace("\r\n", "\n").split("\n")) {
            String p = paragraph.trim();
            if (p.isEmpty()) {
                continue;
            }
            for (int start = 0; start < p.length(); start += CHUNK_SIZE) {
                int end = Math.min(start + CHUNK_SIZE, p.length());
                chunks.add(p.substring(start, end));
            }
        }
        return chunks;
    }

    private String contentTypeOf(String fileName) {
        if (fileName == null) {
            return "text/plain";
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
            return "text/markdown";
        }
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        return "text/plain";
    }

    private void checkPermission(UserContext context, KbDocument document, String from, String to) {
        if (DocumentStatus.PENDING.name().equals(to)) {
            if (!context.isDoctor() && !context.isAdmin()) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
            if (context.isDoctor() && !Objects.equals(document.getUploaderId(), context.getUserId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
            return;
        }
        if (DocumentStatus.PUBLISHED.name().equals(to) || DocumentStatus.REJECTED.name().equals(to)) {
            if (!context.isAdmin()) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
            return;
        }
        if (DocumentStatus.OFFLINE.name().equals(to)) {
            // 管理员可下线任意资料；医生只能下线自己上传的资料，防止越权下线他人已发布的科普资料
            boolean allowed = context.isAdmin()
                    || (context.isDoctor() && Objects.equals(document.getUploaderId(), context.getUserId()));
            if (!allowed) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
            return;
        }
        if (DocumentStatus.DRAFT.name().equals(to)) {
            if (!context.isAdmin() && !Objects.equals(document.getUploaderId(), context.getUserId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
            return;
        }
        throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION.getCode(), "不支持的目标状态 " + to);
    }

    private boolean isLegal(String from, String to) {
        Set<String> allowed = switch (DocumentStatus.valueOf(from)) {
            case DRAFT -> Set.of(DocumentStatus.PENDING.name());
            case PENDING -> Set.of(DocumentStatus.PUBLISHED.name(), DocumentStatus.REJECTED.name());
            case PUBLISHED -> Set.of(DocumentStatus.OFFLINE.name());
            case REJECTED -> Set.of(DocumentStatus.DRAFT.name());
            case OFFLINE -> Set.of(DocumentStatus.PENDING.name());
        };
        return allowed.contains(to);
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

    private DocumentVO toVO(KbDocument document) {
        return toVO(document, diseaseNames(List.of(document.getDiseaseId())),
                userNames(List.of(document.getUploaderId())));
    }

    private DocumentVO toVO(KbDocument document, Map<Long, String> diseaseNames, Map<Long, String> userNames) {
        DocumentVO vo = new DocumentVO();
        vo.setId(document.getId());
        vo.setDiseaseId(document.getDiseaseId());
        vo.setDiseaseName(diseaseNames.get(document.getDiseaseId()));
        vo.setTitle(document.getTitle());
        vo.setFileName(document.getFileName());
        vo.setFileSize(document.getFileSize());
        vo.setSource(document.getSource());
        vo.setUploaderId(document.getUploaderId());
        vo.setUploaderName(userNames.get(document.getUploaderId()));
        vo.setStatus(document.getStatus());
        vo.setRejectReason(document.getRejectReason());
        vo.setPublishedAt(document.getPublishedAt());
        vo.setCreatedAt(document.getCreatedAt());
        return vo;
    }
}