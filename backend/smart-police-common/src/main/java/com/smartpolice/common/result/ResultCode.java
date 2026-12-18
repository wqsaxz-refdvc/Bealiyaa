package com.smartpolice.common.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务响应码。
 * <p>1xxx 为业务语义错误，4xx/5xx 与 HTTP 状态码保持一致。</p>
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(200, "操作成功"),

    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "登录已过期或未登录"),
    FORBIDDEN(403, "没有访问权限"),
    NOT_FOUND(404, "请求的资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方法不支持"),
    CONFLICT(409, "数据冲突"),
    TOO_MANY_REQUESTS(429, "请求过于频繁"),
    INTERNAL_ERROR(500, "系统繁忙，请稍后再试"),

    DATA_NOT_FOUND(1001, "数据不存在"),
    DATA_ALREADY_EXISTS(1002, "数据已存在"),
    STATUS_NOT_ALLOWED(1003, "当前状态不允许该操作"),
    LOGIN_FAILED(1004, "用户名或密码错误"),
    ACCOUNT_LOCKED(1005, "账号已被锁定，请稍后再试"),
    ACCOUNT_DISABLED(1006, "账号已被停用"),
    REPEAT_SUBMIT(1007, "请勿重复提交"),
    OLD_PASSWORD_ERROR(1008, "原密码不正确"),
    SENSITIVE_FORBIDDEN(1009, "无权查看敏感信息明文");

    private final int code;
    private final String message;
}
