package com.smartpolice.common.constant;

/**
 * 通用常量。
 */
public final class CommonConstants {

    private CommonConstants() {
    }

    /** 正常状态 */
    public static final String STATUS_NORMAL = "0";
    /** 停用状态 */
    public static final String STATUS_DISABLED = "1";
    /** 成功 */
    public static final String SUCCESS = "0";
    /** 失败 */
    public static final String FAIL = "1";
    /** 顶级节点 ID */
    public static final long ROOT_ID = 0L;
    /** 逻辑删除：未删除 */
    public static final int NOT_DELETED = 0;
}
