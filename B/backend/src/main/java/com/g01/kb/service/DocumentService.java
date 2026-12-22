package com.g01.kb.service;

import com.g01.kb.common.PageResult;
import com.g01.kb.dto.DocumentCreateDTO;
import com.g01.kb.dto.DocumentQueryDTO;
import com.g01.kb.dto.StatusActionDTO;
import com.g01.kb.vo.DocumentDetailVO;
import com.g01.kb.vo.DocumentVO;
import org.springframework.web.multipart.MultipartFile;

public interface DocumentService {

    DocumentVO create(DocumentCreateDTO dto, MultipartFile file);

    PageResult<DocumentVO> page(DocumentQueryDTO query);

    DocumentDetailVO detail(Long id);

    void changeStatus(Long id, StatusActionDTO action);

    void delete(Long id);

    void rebuildIndex();
}