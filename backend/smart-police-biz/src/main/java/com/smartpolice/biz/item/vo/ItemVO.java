package com.smartpolice.biz.item.vo;

import com.smartpolice.biz.item.entity.Item;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物品展示对象。
 */
@Data
public class ItemVO {

    private Long id;
    private String code;
    private String name;
    private String itemType;
    private Integer quantity;
    private BigDecimal value;
    private String status;
    private Long caseId;
    private String caseName;
    private Long deptId;
    private String deptName;
    private String keeper;
    private LocalDateTime registerTime;
    private String remark;
    private LocalDateTime createTime;

    public static ItemVO from(Item item) {
        ItemVO vo = new ItemVO();
        vo.setId(item.getId());
        vo.setCode(item.getCode());
        vo.setName(item.getName());
        vo.setItemType(item.getItemType());
        vo.setQuantity(item.getQuantity());
        vo.setValue(item.getValue());
        vo.setStatus(item.getStatus());
        vo.setCaseId(item.getCaseId());
        vo.setCaseName(item.getCaseName());
        vo.setDeptId(item.getDeptId());
        vo.setDeptName(item.getDeptName());
        vo.setKeeper(item.getKeeper());
        vo.setRegisterTime(item.getRegisterTime());
        vo.setRemark(item.getRemark());
        vo.setCreateTime(item.getCreateTime());
        return vo;
    }
}
