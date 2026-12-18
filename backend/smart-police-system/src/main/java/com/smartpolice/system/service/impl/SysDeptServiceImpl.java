package com.smartpolice.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.util.TreeUtils;
import com.smartpolice.system.domain.dto.DeptSaveRequest;
import com.smartpolice.system.domain.entity.SysDept;
import com.smartpolice.system.domain.vo.DeptVO;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.mapper.SysUserMapper;
import com.smartpolice.system.service.SysDeptService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SysDeptServiceImpl implements SysDeptService {

    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;

    @Override
    public List<DeptVO> tree(String name, String status) {
        LambdaQueryWrapper<SysDept> wrapper = new LambdaQueryWrapper<SysDept>()
                .like(StringUtils.hasText(name), SysDept::getName, name)
                .eq(StringUtils.hasText(status), SysDept::getStatus, status)
                .orderByAsc(SysDept::getParentId, SysDept::getSortOrder);
        List<DeptVO> nodes = deptMapper.selectList(wrapper).stream().map(DeptVO::from).toList();
        return TreeUtils.build(nodes, DeptVO::getId, DeptVO::getParentId, DeptVO::getChildren, DeptVO::setChildren);
    }

    @Override
    public List<SysDept> listAll() {
        return deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getStatus, CommonConstants.STATUS_NORMAL)
                .orderByAsc(SysDept::getParentId, SysDept::getSortOrder));
    }

    @Override
    public SysDept getById(Long id) {
        return deptMapper.selectById(id);
    }

    @Override
    public List<Long> descendantIds(Long deptId) {
        return deptMapper.selectSelfAndDescendants(deptId).stream().map(SysDept::getId).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DeptSaveRequest request) {
        SysDept parent = requireParent(request.getParentId());
        checkCodeUnique(request.getCode(), null);
        SysDept dept = new SysDept();
        BeanUtils.copyProperties(request, dept);
        dept.setAncestors(parent.getAncestors() + "," + parent.getId());
        if (dept.getStatus() == null) {
            dept.setStatus(CommonConstants.STATUS_NORMAL);
        }
        if (dept.getSortOrder() == null) {
            dept.setSortOrder(0);
        }
        if (dept.getShareable() == null) {
            dept.setShareable(1);
        }
        deptMapper.insert(dept);
        return dept.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DeptSaveRequest request) {
        SysDept existing = deptMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("部门不存在");
        }
        checkCodeUnique(request.getCode(), id);
        SysDept parent = requireParent(request.getParentId());
        if (isDescendant(parent.getId(), id)) {
            throw ServiceException.badRequest("上级部门不能是自己或自己的下级部门");
        }
        String newAncestors = parent.getAncestors() + "," + parent.getId();
        SysDept dept = new SysDept();
        BeanUtils.copyProperties(request, dept);
        dept.setId(id);
        dept.setAncestors(newAncestors);
        deptMapper.updateById(dept);

        if (!newAncestors.equals(existing.getAncestors())) {
            // 祖级链变化时同步所有下级部门
            List<SysDept> children = deptMapper.selectSelfAndDescendants(id).stream()
                    .filter(d -> !d.getId().equals(id)).toList();
            for (SysDept child : children) {
                SysDept update = new SysDept();
                update.setId(child.getId());
                update.setAncestors(newAncestors + child.getAncestors()
                        .substring(existing.getAncestors().length()));
                deptMapper.updateById(update);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysDept existing = deptMapper.selectById(id);
        if (existing == null) {
            return;
        }
        if (deptMapper.selectCount(new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, id)) > 0) {
            throw ServiceException.badRequest("存在下级部门，无法删除");
        }
        if (userMapper.countByDeptId(id) > 0) {
            throw ServiceException.badRequest("部门下存在用户，无法删除");
        }
        deptMapper.deleteById(id);
    }

    private SysDept requireParent(Long parentId) {
        SysDept parent = parentId == null ? null : deptMapper.selectById(parentId);
        if (parent == null) {
            throw ServiceException.badRequest("上级部门不存在");
        }
        return parent;
    }

    /**
     * 判断 candidateId 是否就是 ancestorId 或位于其下级。
     * <p>ancestors 形如 "0,1,2"（末位节点没有尾逗号），用 contains(",id,") 会漏判末位父节点，
     * 导致把父级改成自己的直接子部门能通过校验并形成环；这里按逗号拆分后精确匹配并包含自身。</p>
     */
    private boolean isDescendant(Long candidateId, Long ancestorId) {
        if (candidateId.equals(ancestorId)) {
            return true;
        }
        SysDept candidate = deptMapper.selectById(candidateId);
        if (candidate == null || !StringUtils.hasText(candidate.getAncestors())) {
            return false;
        }
        String target = String.valueOf(ancestorId);
        for (String part : candidate.getAncestors().split(",")) {
            if (target.equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    private void checkCodeUnique(String code, Long excludeId) {
        long count = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getCode, code)
                .ne(excludeId != null, SysDept::getId, excludeId));
        if (count > 0) {
            throw ServiceException.conflict("部门编码已存在: " + code);
        }
    }
}
