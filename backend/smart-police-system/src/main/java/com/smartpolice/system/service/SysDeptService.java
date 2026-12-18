package com.smartpolice.system.service;

import com.smartpolice.system.domain.dto.DeptSaveRequest;
import com.smartpolice.system.domain.entity.SysDept;
import com.smartpolice.system.domain.vo.DeptVO;

import java.util.List;

public interface SysDeptService {

    List<DeptVO> tree(String name, String status);

    List<SysDept> listAll();

    SysDept getById(Long id);

    /** 部门及其全部下级部门的 ID（含自身） */
    List<Long> descendantIds(Long deptId);

    Long create(DeptSaveRequest request);

    void update(Long id, DeptSaveRequest request);

    void delete(Long id);
}
