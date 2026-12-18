package com.smartpolice.system.domain.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class LoginLogQuery extends PageQuery {

    private String username;
    private String status;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
}
