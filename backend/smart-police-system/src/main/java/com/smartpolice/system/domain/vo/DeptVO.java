package com.smartpolice.system.domain.vo;

import com.smartpolice.system.domain.entity.SysDept;
import lombok.Data;

import java.util.List;

@Data
public class DeptVO {

    private Long id;
    private Long parentId;
    private String ancestors;
    private String code;
    private String name;
    private String leader;
    private String phone;
    private Integer sortOrder;
    private String status;
    private Integer shareable;
    private String remark;
    private List<DeptVO> children;

    public static DeptVO from(SysDept dept) {
        DeptVO vo = new DeptVO();
        vo.setId(dept.getId());
        vo.setParentId(dept.getParentId());
        vo.setAncestors(dept.getAncestors());
        vo.setCode(dept.getCode());
        vo.setName(dept.getName());
        vo.setLeader(dept.getLeader());
        vo.setPhone(dept.getPhone());
        vo.setSortOrder(dept.getSortOrder());
        vo.setStatus(dept.getStatus());
        vo.setShareable(dept.getShareable());
        vo.setRemark(dept.getRemark());
        return vo;
    }
}
