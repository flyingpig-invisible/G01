package com.g01.kb.service;

import com.g01.kb.dto.LoginDTO;
import com.g01.kb.dto.RegisterDTO;
import com.g01.kb.vo.LoginVO;
import com.g01.kb.vo.UserVO;

public interface AuthService {

    UserVO register(RegisterDTO dto);

    LoginVO login(LoginDTO dto);

    UserVO currentUser();
}