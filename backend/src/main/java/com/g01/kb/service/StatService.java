package com.g01.kb.service;

import com.g01.kb.vo.StatDiseaseVO;
import com.g01.kb.vo.StatOverviewVO;

import java.util.List;

public interface StatService {

    StatOverviewVO overview();

    /**
     * 病种统计下钻：按疾病分类分组统计提问量、依据命中/拒答、命中率与已发布资料数
     */
    List<StatDiseaseVO> diseases();
}
