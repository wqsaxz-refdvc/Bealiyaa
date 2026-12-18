package com.smartpolice.biz.share.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ShareApplyRequest {

    @NotNull(message = "接收部门不能为空")
    private Long toDeptId;

    @NotBlank(message = "数据类型不能为空")
    private String dataType;

    @NotEmpty(message = "请选择需要共享的数据")
    private List<@NotNull(message = "共享数据ID不能为空") Long> dataIds;

    @Size(max = 500, message = "共享事由长度不能超过 500")
    private String reason;

    /** 授权有效小时数，缺省 24 小时 */
    @Min(value = 1, message = "授权时长最小为 1 小时")
    @Max(value = 720, message = "授权时长最大为 720 小时")
    private Integer expireHours;
}
