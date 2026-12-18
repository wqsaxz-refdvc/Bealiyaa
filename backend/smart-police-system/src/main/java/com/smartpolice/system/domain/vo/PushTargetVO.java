package com.smartpolice.system.domain.vo;

import lombok.Data;

/**
 * 实时推送目标用户（内部使用，不对外暴露）。
 *
 * <p>推送预警时既要拿到部门下用户 ID，也要知道其数据范围是否属于「仅本人」，
 * 通过一条聚合 SQL 批量查出，避免在推送循环里逐个用户查角色与数据范围。</p>
 */
@Data
public class PushTargetVO {

    /** 用户 ID */
    private Long userId;

    /** 数据范围是否仅为「仅本人」：true 时只能接收本人承办的预警推送 */
    private Boolean selfOnly;
}
