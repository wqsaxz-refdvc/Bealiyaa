package com.smartpolice.system.service;

import com.smartpolice.system.domain.dto.LoginRequest;
import com.smartpolice.system.domain.vo.RouterVO;
import com.smartpolice.system.domain.vo.TokenVO;
import com.smartpolice.system.domain.vo.UserInfoVO;

import java.util.List;

public interface AuthService {

    TokenVO login(LoginRequest request);

    void logout(String accessToken);

    TokenVO refresh(String refreshToken);

    UserInfoVO getInfo();

    List<RouterVO> getRouters();
}
