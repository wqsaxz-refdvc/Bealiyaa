package com.smartpolice.system.domain.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class UserQuery extends PageQuery {

    private String username;
    private String nickName;
    private String phone;
    private String status;
    private Long deptId;
}
