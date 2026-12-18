package com.smartpolice.warning.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 全量预警扫描结果。
 *
 * <p>以前手动扫描只返回新增预警条数，某条规则执行异常时会被静默当成 0 条，排障时无从判断。
 * 这里按规则给出成功、失败、跳过（其他实例正在扫描同一条规则）数量与失败规则编码，
 * 满足 totalRules = successRules + failedRules + skippedRules。</p>
 */
@Data
public class WarnScanResultVO {

    /** 本轮参与扫描的启用规则总数 */
    private int totalRules;
    /** 扫描成功（含未命中、正常跳过停用规则）的规则数 */
    private int successRules;
    /** 扫描失败（执行器异常、配置错误、获取锁失败等）的规则数 */
    private int failedRules;
    /** 因其他实例持有扫描锁而跳过的规则数（属于正常并发保护，不算失败） */
    private int skippedRules;
    /** 本轮新增的预警条数 */
    private int createdWarnings;
    /** 失败的规则编码列表，便于快速定位问题规则 */
    private List<String> failedRuleCodes = new ArrayList<>();
}
