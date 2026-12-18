package com.smartpolice.biz.alarm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 警情处警/结案请求。
 */
@Data
public class AlarmHandleRequest {

    @NotBlank(message = "处置结果不能为空")
    @Size(max = 500, message = "处置结果长度不能超过 500")
    private String handleResult;

    /** true 表示处警并直接结案（PENDING/PROCESSING → CLOSED），false 表示进入处理中（PENDING → PROCESSING） */
    private Boolean close;
}
