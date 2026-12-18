package com.smartpolice.system.domain.vo;

import com.smartpolice.system.domain.entity.SysUser;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户展示对象。不含密码等敏感字段。
 */
@Data
public class UserVO {

    private Long id;
    private Long deptId;
    private String deptName;
    private String username;
    private String nickName;
    private String policeNo;
    private String phone;
    private String email;
    private String sex;
    private String status;
    private String loginIp;
    private LocalDateTime loginTime;
    private LocalDateTime createTime;
    private String remark;
    private List<Long> roleIds;

    public static UserVO from(SysUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setDeptId(user.getDeptId());
        vo.setDeptName(user.getDeptName());
        vo.setUsername(user.getUsername());
        vo.setNickName(user.getNickName());
        vo.setPoliceNo(user.getPoliceNo());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setSex(user.getSex());
        vo.setStatus(user.getStatus());
        vo.setLoginIp(user.getLoginIp());
        vo.setLoginTime(user.getLoginTime());
        vo.setCreateTime(user.getCreateTime());
        vo.setRemark(user.getRemark());
        vo.setRoleIds(user.getRoleIds());
        return vo;
    }
}
