package com.smartpolice.analysis.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 图表通用二元组 {@code [{name, value}]}。
 * <p>9.8 节约定饼图/柱状图统一返回该结构：字典类维度（警情类型、状态、来源、风险等级等）
 * 的 name 存英文编码，中文名由前端通过字典接口翻译；部门、时段等维度直接存可读标签。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NameValueVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private Long value;
}
