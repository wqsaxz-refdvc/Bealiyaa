package com.smartpolice.biz.share.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 共享数据快照条目（脱敏摘要）。
 * <p>不同 dataType 只填充对应字段，空字段不参与序列化；人员不查询也不返回身份证号、手机号。</p>
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ShareDataVO {

    private Long id;

    /** 人员编号 / 警情编号 / 案件编号 / 场所编号 / 物品编号 */
    private String code;

    /** 人员姓名（脱敏）/ 案件名称 / 场所名称 / 物品名称 */
    private String name;

    /** 警情标题 */
    private String title;

    /** 警情时间 */
    private LocalDateTime time;

    /** 警情类型 / 案件类型 / 场所类别 / 物品类别 */
    private String type;

    /** 警情状态 / 案件状态 */
    private String status;

    /** 场所风险等级 */
    private String riskLevel;

    /** 物品数量 */
    private Integer quantity;

    /** 物品价值 */
    private BigDecimal value;

    /** 数据所属部门，仅用于共享申请时的数据范围校验，不返回前端 */
    @JsonIgnore
    private Long deptId;

    /** 创建人账号（人员/场所/物品按创建人口径校验），仅用于校验，不返回前端 */
    @JsonIgnore
    private String createBy;

    /** 警情承办人 ID（警情按承办人口径校验），仅用于校验，不返回前端 */
    @JsonIgnore
    private Long handleUserId;

    /** 案件承办人 ID（案件按承办人口径校验），仅用于校验，不返回前端 */
    @JsonIgnore
    private Long officerId;
}
