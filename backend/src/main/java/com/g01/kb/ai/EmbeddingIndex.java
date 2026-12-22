package com.g01.kb.ai;

import com.g01.kb.vo.RetrievalResultVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内向量索引：发布时写入、下线时移除，服务重启后从数据库重建
 */
@Slf4j
@Component
public class EmbeddingIndex {

    private final Map<Long, IndexEntry> entries = new ConcurrentHashMap<>();

    public void put(Long chunkKey, Long documentId, Integer chunkNo, String title, String content, List<Double> vector) {
        if (vector == null || vector.isEmpty()) {
            return;
        }
        entries.put(chunkKey, new IndexEntry(documentId, chunkNo, title, content, vector));
    }

    public void removeByDocument(Long documentId) {
        entries.entrySet().removeIf(e -> e.getValue().documentId().equals(documentId));
    }

    public void clear() {
        entries.clear();
    }

    public int size() {
        return entries.size();
    }

    /**
     * 按余弦相似度检索 Top-K
     */
    public List<RetrievalResultVO> search(List<Double> queryVector, int topK) {
        if (queryVector == null || queryVector.isEmpty() || entries.isEmpty()) {
            return List.of();
        }
        List<RetrievalResultVO> results = new ArrayList<>();
        entries.values().forEach(entry -> {
            double score = cosine(queryVector, entry.vector());
            RetrievalResultVO vo = new RetrievalResultVO();
            vo.setDocumentId(entry.documentId());
            vo.setDocumentTitle(entry.title());
            vo.setChunkNo(entry.chunkNo());
            vo.setContent(entry.content());
            vo.setScore(score);
            results.add(vo);
        });
        results.sort(Comparator.comparing(RetrievalResultVO::getScore).reversed());
        return results.size() > topK ? new ArrayList<>(results.subList(0, topK)) : results;
    }

    /**
     * 按文档整体重建：先算出新条目再整体替换，避免重建中途检索到空索引
     */
    public void replaceDocument(Long documentId, List<ChunkVector> chunks) {
        removeByDocument(documentId);
        for (ChunkVector chunk : chunks) {
            put(documentId * 100000L + chunk.chunkNo(), documentId, chunk.chunkNo(),
                    chunk.title(), chunk.content(), chunk.vector());
        }
    }

    private double cosine(List<Double> a, List<Double> b) {
        int len = Math.min(a.size(), b.size());
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < len; i++) {
            dot += a.get(i) * b.get(i);
            normA += a.get(i) * a.get(i);
            normB += b.get(i) * b.get(i);
        }
        if (normA == 0 || normB == 0) {
            return 0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public record ChunkVector(Integer chunkNo, String title, String content, List<Double> vector) {
    }

    private record IndexEntry(Long documentId, Integer chunkNo, String title, String content, List<Double> vector) {
    }
}