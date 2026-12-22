package com.g01.kb.service;

import com.g01.kb.dto.DiseaseSaveDTO;
import com.g01.kb.vo.DiseaseVO;

import java.util.List;

public interface DiseaseService {

    List<DiseaseVO> list();

    DiseaseVO getById(Long id);

    DiseaseVO create(DiseaseSaveDTO dto);

    DiseaseVO update(Long id, DiseaseSaveDTO dto);

    void changeStatus(Long id, Integer status);
}