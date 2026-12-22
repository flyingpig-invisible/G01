package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.g01.kb.entity.ChronicDisease;
import com.g01.kb.entity.KbDocument;
import com.g01.kb.entity.QaTicket;
import com.g01.kb.mapper.ChronicDiseaseMapper;
import com.g01.kb.mapper.KbDocumentMapper;
import com.g01.kb.mapper.QaTicketMapper;
import com.g01.kb.service.StatService;
import com.g01.kb.vo.StatDiseaseVO;
import com.g01.kb.vo.StatItemVO;
import com.g01.kb.vo.StatOverviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 统计：按问答单据上的依据标记统计命中率、拒答率，并按疾病分组；
 * 另提供病种维度下钻（diseases）与各病种已发布资料数
 */
@Service
@RequiredArgsConstructor
public class StatServiceImpl implements StatService {

    private final QaTicketMapper qaTicketMapper;
    private final KbDocumentMapper kbDocumentMapper;
    private final ChronicDiseaseMapper chronicDiseaseMapper;

    @Override
    public StatOverviewVO overview() {
        Long total = qaTicketMapper.selectCount(new QueryWrapper<>());
        long totalCount = total == null ? 0L : total;
        List<Map<String, Object>> grouped = groupByDisease();

        Map<Long, String> diseaseNames = chronicDiseaseMapper.selectList(null).stream()
                .collect(Collectors.toMap(ChronicDisease::getId, ChronicDisease::getDiseaseName));

        List<StatItemVO> items = grouped.stream().map(row -> {
            Long itemDiseaseId = toLongOrNull(row.get("diseaseId"));
            StatItemVO item = new StatItemVO();
            item.setDiseaseId(itemDiseaseId);
            item.setName(diseaseNames.getOrDefault(itemDiseaseId == null ? -1L : itemDiseaseId, "未分类"));
            item.setTotal(toLong(row.get("total")));
            item.setFound(toLong(row.get("found")));
            item.setNone(toLong(row.get("none")));
            item.setAnswered(toLong(row.get("answered")));
            item.setUserData(toLong(row.get("userData")));
            return item;
        }).toList();

        long foundSum = items.stream().mapToLong(StatItemVO::getFound).sum();
        long noneSum = items.stream().mapToLong(StatItemVO::getNone).sum();
        long answeredSum = items.stream().mapToLong(StatItemVO::getAnswered).sum();
        long userDataSum = items.stream().mapToLong(StatItemVO::getUserData).sum();

        StatOverviewVO vo = new StatOverviewVO();
        vo.setTotalTickets(totalCount);
        vo.setAnsweredTickets(answeredSum);
        vo.setKbEvidenceTickets(foundSum);
        vo.setRefusedTickets(noneSum);
        // 口径修正（原实现误取 foundSum）：结合用户补充数据的作答数 = answer_source 为 USER_DATA / KB_AND_USER
        vo.setUserDataTickets(userDataSum);
        vo.setHitRate(rate(foundSum, totalCount));
        vo.setRefuseRate(rate(noneSum, totalCount));
        vo.setPublishedDocuments(kbDocumentMapper.selectCount(new QueryWrapper<KbDocument>()
                .eq("status", "PUBLISHED")));
        vo.setDiseaseStats(items);
        return vo;
    }

    @Override
    public List<StatDiseaseVO> diseases() {
        Map<Long, Map<String, Object>> grouped = groupByDisease().stream()
                .filter(row -> row.get("diseaseId") != null)
                .collect(Collectors.toMap(row -> Long.valueOf(row.get("diseaseId").toString()),
                        row -> row, (a, b) -> a));
        Map<Long, Long> published = publishedCountByDisease();

        List<ChronicDisease> all = chronicDiseaseMapper.selectList(
                new QueryWrapper<ChronicDisease>().orderByAsc("sort_no"));
        List<StatDiseaseVO> list = new ArrayList<>();
        for (ChronicDisease disease : all) {
            Map<String, Object> row = grouped.getOrDefault(disease.getId(), Map.of());
            long total = toLong(row.get("total"));
            long found = toLong(row.get("found"));
            long none = toLong(row.get("none"));
            StatDiseaseVO vo = new StatDiseaseVO();
            vo.setDiseaseId(disease.getId());
            vo.setDiseaseName(disease.getDiseaseName());
            vo.setTotal(total);
            vo.setFound(found);
            vo.setNone(none);
            vo.setAnswered(toLong(row.get("answered")));
            vo.setUserData(toLong(row.get("userData")));
            vo.setHitRate(rate(found, total));
            vo.setRefuseRate(rate(none, total));
            vo.setPublishedDocuments(published.getOrDefault(disease.getId(), 0L));
            list.add(vo);
        }
        return list;
    }

    /**
     * 按疾病分组聚合：提问数、依据命中/未命中、已作答、结合用户数据作答
     */
    private List<Map<String, Object>> groupByDisease() {
        return qaTicketMapper.selectMaps(new QueryWrapper<QaTicket>()
                .select("disease_id AS diseaseId",
                        "COUNT(*) AS total",
                        "SUM(CASE WHEN evidence_flag = 'FOUND' THEN 1 ELSE 0 END) AS found",
                        "SUM(CASE WHEN evidence_flag = 'NONE' THEN 1 ELSE 0 END) AS none",
                        "SUM(CASE WHEN status = 'ANSWERED' THEN 1 ELSE 0 END) AS answered",
                        "SUM(CASE WHEN answer_source IN ('USER_DATA','KB_AND_USER') THEN 1 ELSE 0 END) AS userData")
                .groupBy("disease_id"));
    }

    /**
     * 各病种已发布资料数（分组聚合）
     */
    private Map<Long, Long> publishedCountByDisease() {
        List<Map<String, Object>> rows = kbDocumentMapper.selectMaps(new QueryWrapper<KbDocument>()
                .select("disease_id AS diseaseId", "COUNT(*) AS cnt")
                .eq("status", "PUBLISHED")
                .groupBy("disease_id"));
        return rows.stream()
                .filter(row -> row.get("diseaseId") != null)
                .collect(Collectors.toMap(row -> Long.valueOf(row.get("diseaseId").toString()),
                        row -> toLong(row.get("cnt")), (a, b) -> a));
    }

    private Double rate(long part, long total) {
        if (total == 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(part * 100.0 / total).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private Long toLong(Object value) {
        return value == null ? 0L : Long.valueOf(value.toString());
    }

    private Long toLongOrNull(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }
}
