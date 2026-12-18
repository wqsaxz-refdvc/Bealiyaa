package com.smartpolice.system.service;

import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.system.domain.dto.PasswordUpdateRequest;
import com.smartpolice.system.domain.dto.UserCreateRequest;
import com.smartpolice.system.domain.dto.UserQuery;
import com.smartpolice.system.domain.dto.UserUpdateRequest;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.domain.vo.UserVO;

public interface SysUserService {

    PageResult<UserVO> page(UserQuery query);

    UserVO get(Long id);

    SysUser getRawByUsername(String username);

    SysUser getRawById(Long id);

    /** 可选用户（下拉框），受数据权限约束 */
    java.util.List<com.smartpolice.system.domain.vo.OptionVO> options();

    Long create(UserCreateRequest request);

    void update(Long id, UserUpdateRequest request);

    void delete(Long id);

    void resetPassword(Long id, String password);

    void changePassword(Long userId, PasswordUpdateRequest request);

    void updateLoginInfo(Long userId, String ip);

    /** 组装登录上下文：角色、权限标识、数据范围 */
    LoginUser buildLoginUser(SysUser user);
}
