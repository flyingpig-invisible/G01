package com.g01.kb.service;

import com.g01.kb.common.PageResult;
import com.g01.kb.dto.UserQueryDTO;
import com.g01.kb.vo.UserVO;

import java.util.List;

public interface UserService {

    PageResult<UserVO> page(UserQueryDTO query);

    void changeStatus(Long userId, Integer status);

    /** 启用中的医生，可按科室筛选（患者转人工用） */
    List<UserVO> listDoctors(String department);

    /** 医生已维护的科室清单 */
    List<String> listDepartments();
}