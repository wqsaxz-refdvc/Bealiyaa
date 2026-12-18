package com.smartpolice.warning.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 预警派发入参。
 */
@Data
public class WarnAssignRequest {

    @NotNull(message = "承办人不能为空")
    private Long assigneeId;

    @Size(max = 1000, message = "派发说明长度不能超过 1000")
    private String note;
}
