package com.smartpolice.biz.item.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 修改物品请求。未传的可选字段保持原值。
 */
@Data
public class ItemUpdateRequest {

    @NotBlank(message = "物品名称不能为空")
    @Size(max = 100, message = "物品名称长度不能超过 100")
    private String name;

    @NotBlank(message = "物品类别不能为空")
    @Size(max = 32, message = "物品类别长度不能超过 32")
    private String itemType;

    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量不能小于 1")
    private Integer quantity;

    @NotNull(message = "价值不能为空")
    @DecimalMin(value = "0", message = "价值不能小于 0")
    @Digits(integer = 10, fraction = 2, message = "价值最多 10 位整数、2 位小数")
    private BigDecimal value;

    /** 物品状态（字典 ITEM_STATUS），不传保持原值 */
    @Size(max = 16, message = "物品状态长度不能超过 16")
    private String status;

    /** 所属案件，可为空；不传保持原值 */
    private Long caseId;

    /** 保管部门，不传保持原值；传值时需在可见范围内 */
    private Long deptId;

    @Size(max = 50, message = "保管人长度不能超过 50")
    private String keeper;

    /** 登记时间，不传保持原值 */
    private LocalDateTime registerTime;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
