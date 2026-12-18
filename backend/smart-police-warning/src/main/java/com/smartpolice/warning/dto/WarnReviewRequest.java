package com.smartpolice.warning.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 预警复核入参：通过则进入 RESOLVED，退回则回到 PROCESSING 重新处理。
 */
@Data
public class WarnReviewRequest {

    @NotNull(message = "复核结果不能为空")
    private Boolean approved;

    @Size(max = 1000, message = "复核意见长度不能超过 1000")
    private String note;
}
