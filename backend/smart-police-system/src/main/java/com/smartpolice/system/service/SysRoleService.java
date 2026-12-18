package com.smartpolice.system.service;

import com.smartpolice.common.domain.PageQuery;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.RoleSaveRequest;
import com.smartpolice.system.domain.entity.SysRole;

import java.util.List;

public interface SysRoleService {

    PageResult<SysRole> page(PageQuery pageQuery, String keyword, String status);

    List<SysRole> listAll();

    SysRole getById(Long id);

    List<SysRole> listByUserId(Long userId);

    List<Long> listMenuIds(Long roleId);

    List<Long> listDeptIds(Long roleId);

    Long create(RoleSaveRequest request);

    void update(Long id, RoleSaveRequest request);

    void delete(Long id);
}
