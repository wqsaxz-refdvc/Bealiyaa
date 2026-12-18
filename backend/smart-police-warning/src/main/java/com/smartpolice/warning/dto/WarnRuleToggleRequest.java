package com.smartpolice.warning.dto;

import lombok.Data;

/**
 * 规则启停入参：同时兼容查询参数 {@code ?enabled=true} 与 JSON 请求体 {@code {"enabled": true}}。
 */
@Data
public class WarnRuleToggleRequest {

    private Boolean enabled;
}
