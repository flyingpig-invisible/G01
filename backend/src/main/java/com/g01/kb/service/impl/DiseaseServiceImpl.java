package com.g01.kb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.g01.kb.common.BusinessException;
import com.g01.kb.dto.DiseaseSaveDTO;
import com.g01.kb.entity.ChronicDisease;
import com.g01.kb.entity.KbDocument;
import com.g01.kb.mapper.ChronicDiseaseMapper;
import com.g01.kb.mapper.KbDocumentMapper;
import com.g01.kb.service.DiseaseService;
import com.g01.kb.vo.DiseaseVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DiseaseServiceImpl implements DiseaseService {

    private final ChronicDiseaseMapper chronicDiseaseMapper;
    private final KbDocumentMapper kbDocumentMapper;

    @Override
    public List<DiseaseVO> list() {
        List<ChronicDisease> list = chronicDiseaseMapper.selectList(new LambdaQueryWrapper<ChronicDisease>()
                .eq(ChronicDisease::getStatus, 1)
                .orderByAsc(ChronicDisease::getSortNo));
        return list.stream().map(this::toVO).toList();
    }

    @Override
    public DiseaseVO getById(Long id) {
        ChronicDisease disease = chronicDiseaseMapper.selectById(id);
        if (disease == null) {
            throw new BusinessException("疾病分类不存在");
        }
        return toVO(disease);
    }

    @Override
    public DiseaseVO create(DiseaseSaveDTO dto) {
        Long exists = chronicDiseaseMapper.selectCount(new LambdaQueryWrapper<ChronicDisease>()
                .eq(ChronicDisease::getDiseaseCode, dto.getDiseaseCode()));
        if (exists != null && exists > 0) {
            throw new BusinessException("疾病编码已存在");
        }
        ChronicDisease disease = new ChronicDisease();
        disease.setDiseaseCode(dto.getDiseaseCode());
        disease.setDiseaseName(dto.getDiseaseName());
        disease.setDescription(dto.getDescription());
        disease.setSortNo(dto.getSortNo() == null ? 99 : dto.getSortNo());
        disease.setStatus(1);
        disease.setCreatedAt(LocalDateTime.now());
        disease.setUpdatedAt(LocalDateTime.now());
        chronicDiseaseMapper.insert(disease);
        return toVO(disease);
    }

    @Override
    public DiseaseVO update(Long id, DiseaseSaveDTO dto) {
        ChronicDisease disease = chronicDiseaseMapper.selectById(id);
        if (disease == null) {
            throw new BusinessException("疾病分类不存在");
        }
        disease.setDiseaseName(dto.getDiseaseName());
        disease.setDescription(dto.getDescription());
        disease.setSortNo(dto.getSortNo() == null ? disease.getSortNo() : dto.getSortNo());
        disease.setUpdatedAt(LocalDateTime.now());
        chronicDiseaseMapper.updateById(disease);
        return toVO(disease);
    }

    @Override
    public void changeStatus(Long id, Integer status) {
        ChronicDisease disease = chronicDiseaseMapper.selectById(id);
        if (disease == null) {
            throw new BusinessException("疾病分类不存在");
        }
        disease.setStatus(status);
        disease.setUpdatedAt(LocalDateTime.now());
        chronicDiseaseMapper.updateById(disease);
    }

    private DiseaseVO toVO(ChronicDisease disease) {
        DiseaseVO vo = new DiseaseVO();
        vo.setId(disease.getId());
        vo.setDiseaseCode(disease.getDiseaseCode());
        vo.setDiseaseName(disease.getDiseaseName());
        vo.setDescription(disease.getDescription());
        vo.setSortNo(disease.getSortNo());
        vo.setStatus(disease.getStatus());
        vo.setCreatedAt(disease.getCreatedAt());
        Long count = kbDocumentMapper.selectCount(new LambdaQueryWrapper<KbDocument>()
                .eq(KbDocument::getDiseaseId, disease.getId())
                .eq(KbDocument::getStatus, "PUBLISHED"));
        vo.setPublishedCount(count == null ? 0L : count);
        return vo;
    }
}