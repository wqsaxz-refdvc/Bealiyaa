package com.smartpolice.system.security;

import com.smartpolice.common.security.SecurityUtils;
import org.springframework.stereotype.Service;

/**
 * 方法级鉴权用的权限服务，注册名为 {@code ss}。
 *
 * <pre>
 * &#64;PreAuthorize("@ss.hasPermi('alarm:add')")
 * </pre>
 */
@Service("ss")
public class PermissionService {

    public boolean hasPermi(String perm) {
        return SecurityUtils.hasPermi(perm);
    }

    public boolean hasAnyPermi(String... perms) {
        return SecurityUtils.hasAnyPermi(perms);
    }

    public boolean hasRole(String roleCode) {
        return SecurityUtils.hasRole(roleCode);
    }
}
