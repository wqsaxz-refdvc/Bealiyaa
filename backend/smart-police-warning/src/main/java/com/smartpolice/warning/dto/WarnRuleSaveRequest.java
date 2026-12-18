package com.smartpolice.warning.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 预警规则新增 / 修改入参。
 *
 * <p>规则编码、规则类型、指标键、比较运算符、作用范围、级别、Cron 的语义校验放在
 * WarnRuleServiceImpl 中统一完成（需要结合已注册的执行器与 Quartz 解析器），
 * 这里只做基础的非空、长度与数值范围校验。</p>
 */
@Data
public class WarnRuleSaveRequest {

    @NotBlank(message = "规则编码不能为空")
    @Size(max = 32, message = "规则编码长度不能超过 32")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "规则编码只能包含字母、数字和下划线")
    private String code;

    @NotBlank(message = "规则名称不能为空")
    @Size(max = 100, message = "规则名称长度不能超过 100")
    private String name;

    @NotBlank(message = "规则类型不能为空")
    private String ruleType;

    @NotBlank(message = "指标键不能为空")
    private String metricKey;

    @NotBlank(message = "比较运算符不能为空")
    private String compareOp;

    @NotNull(message = "阈值不能为空")
    @DecimalMin(value = "0", message = "阈值不能小于 0")
    private BigDecimal threshold;

    @NotNull(message = "统计时间窗不能为空")
    @Min(value = 1, message = "统计时间窗最小为 1 小时")
    @Max(value = 8760, message = "统计时间窗最大为 8760 小时")
    private Integer timeWindowHours;

    /** 作用范围：ALL / DEPT / PLACE_TYPE，为空时按 ALL 处理 */
    private String scopeType;

    @Size(max = 255, message = "作用范围取值长度不能超过 255")
    private String scopeValue;

    @NotBlank(message = "预警级别不能为空")
    private String level;

    @NotBlank(message = "Cron 表达式不能为空")
    @Size(max = 64, message = "Cron 表达式长度不能超过 64")
    private String cron;

    @NotNull(message = "去重窗口不能为空")
    @Min(value = 1, message = "去重窗口最小为 1 小时")
    @Max(value = 8760, message = "去重窗口最大为 8760 小时")
    private Integer dedupHours;

    /** 是否启用：1 启用 0 停用，新增时为空默认启用 */
    @Min(value = 0, message = "启用标识只能为 0 或 1")
    @Max(value = 1, message = "启用标识只能为 0 或 1")
    private Integer isEnabled;

    private Integer sortOrder;

    @Size(max = 500, message = "规则说明长度不能超过 500")
    private String description;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
