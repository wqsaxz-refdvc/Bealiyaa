package com.smartpolice.biz.share.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ShareQuery extends PageQuery {

    /** 方向：APPLY 我发起的 / APPROVE 发给我的；缺省按 APPLY 处理 */
    private String direction;

    /** 状态过滤（字典 SHARE_STATUS）；传 EXPIRED 时匹配已过期且未改库的记录 */
    private String status;

    /** 数据类型（字典 SHARE_DATA_TYPE） */
    private String dataType;
}
