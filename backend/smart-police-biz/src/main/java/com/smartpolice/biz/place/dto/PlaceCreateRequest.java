package com.smartpolice.biz.place.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 新增场所请求。编号由号段发号器生成，用户不传。
 */
@Data
public class PlaceCreateRequest {

    @NotBlank(message = "场所名称不能为空")
    @Size(max = 100, message = "场所名称长度不能超过 100")
    private String name;

    @NotBlank(message = "场所类别不能为空")
    @Size(max = 32, message = "场所类别长度不能超过 32")
    private String placeType;

    @NotBlank(message = "详细地址不能为空")
    @Size(max = 255, message = "详细地址长度不能超过 255")
    private String address;

    private BigDecimal longitude;
    private BigDecimal latitude;

    @Size(max = 50, message = "负责人长度不能超过 50")
    private String manager;

    @Size(max = 20, message = "联系电话长度不能超过 20")
    private String phone;

    @Size(max = 16, message = "风险等级长度不能超过 16")
    private String riskLevel;

    @Min(value = 0, message = "是否重点关注只能为 0 或 1")
    @Max(value = 1, message = "是否重点关注只能为 0 或 1")
    private Integer isKey;

    private Long deptId;

    @Size(max = 1, message = "状态长度不能超过 1")
    private String status;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
