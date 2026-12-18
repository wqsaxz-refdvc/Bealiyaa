package com.smartpolice.common.enums;

/**
 * 限流维度。
 */
public enum LimitType {

    /** 全局：所有请求共用一个计数 */
    DEFAULT,
    /** 按登录用户 */
    USER,
    /** 按客户端 IP */
    IP
}
