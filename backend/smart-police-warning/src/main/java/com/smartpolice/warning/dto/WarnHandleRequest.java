package com.smartpolice.warning.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 预警处置动作（接单处理 / 提交复核 / 关闭）的通用入参。
 */
@Data
public class WarnHandleRequest {

    @Size(max = 1000, message = "处理说明长度不能超过 1000")
    private String note;
}
