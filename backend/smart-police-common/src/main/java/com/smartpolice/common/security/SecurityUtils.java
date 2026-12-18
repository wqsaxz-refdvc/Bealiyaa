package com.smartpolice.common.security;

import com.smartpolice.common.constant.SecurityConstants;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;

/**
 * 当前登录用户工具。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser getLoginUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        return principal instanceof LoginUser loginUser ? loginUser : null;
    }

    public static Long getUserId() {
        LoginUser user = getLoginUser();
        return user == null ? null : user.getUserId();
    }

    public static String getUsername() {
        LoginUser user = getLoginUser();
        return user == null ? "system" : user.getUsername();
    }

    public static Long getDeptId() {
        LoginUser user = getLoginUser();
        return user == null ? null : user.getDeptId();
    }

    public static boolean isAdmin() {
        LoginUser user = getLoginUser();
        return user != null && user.isAdmin();
    }

    /**
     * 是否拥有指定权限标识。
     */
    public static boolean hasPermi(String perm) {
        if (perm == null || perm.isBlank()) {
            return false;
        }
        LoginUser user = getLoginUser();
        return user != null && user.hasPermission(perm.trim());
    }

    public static boolean hasAnyPermi(String... perms) {
        return perms != null && Arrays.stream(perms).anyMatch(SecurityUtils::hasPermi);
    }

    public static boolean hasRole(String roleCode) {
        LoginUser user = getLoginUser();
        return user != null && (user.isAdmin() || user.getRoles().contains(roleCode));
    }

    /**
     * 校验一条记录的所属部门是否在当前登录人的数据范围内。
     * <p>列表查询由数据权限拦截器在 SQL 层过滤；按 ID 访问的详情、修改、删除没有 SQL 可改写，
     * 因此在业务层补一次校验，避免「拿到 ID 就能越权访问」的问题。</p>
     *
     * @param deptId 记录所属部门 ID
     * @throws com.smartpolice.common.exception.ServiceException 无权访问时抛出 403
     */
    public static void assertDeptVisible(Long deptId) {
        LoginUser user = getLoginUser();
        if (user == null || user.isAdmin() || "1".equals(user.getDataScope())) {
            return;
        }
        if (deptId == null || user.getDataScopeDeptIds().contains(deptId)) {
            return;
        }
        throw new com.smartpolice.common.exception.ServiceException(
                com.smartpolice.common.result.ResultCode.FORBIDDEN, "无权访问该部门的数据");
    }

    /**
     * 校验「按创建人」口径的记录可见性（人员、场所、物品）。
     * <p>数据范围为「4 仅本人」时，列表查询会被拦截器追加 {@code create_by = 当前账号}；
     * 按 ID 访问的详情、修改、删除没有 SQL 可改写，必须用同样的口径复核，
     * 否则会出现「列表里看不到，但知道 ID 就能读写」的越权。</p>
     *
     * @param deptId   记录所属部门 ID
     * @param createBy 记录创建人账号
     */
    public static void assertCreatorVisible(Long deptId, String createBy) {
        String username = getUsername();
        assertOwnerVisible(deptId, createBy != null && createBy.equals(username));
    }

    /**
     * 校验「按承办人」口径的记录可见性（警情 handle_user_id、案件 officer_id）。
     *
     * @param deptId         记录所属部门 ID
     * @param handlerUserId  承办人用户 ID
     */
    public static void assertHandlerVisible(Long deptId, Long handlerUserId) {
        Long userId = getUserId();
        assertOwnerVisible(deptId, handlerUserId != null && handlerUserId.equals(userId));
    }

    private static void assertOwnerVisible(Long deptId, boolean isOwner) {
        assertDeptVisible(deptId);
        LoginUser user = getLoginUser();
        // 只有「仅本人」范围才需要追加归属判断，其余范围部门校验通过即可
        if (user == null || user.isAdmin() || !"4".equals(user.getDataScope()) || isOwner) {
            return;
        }
        throw new com.smartpolice.common.exception.ServiceException(
                com.smartpolice.common.result.ResultCode.FORBIDDEN, "无权访问他人经办或创建的数据");
    }

    public static boolean isSuperAdminRole(String roleCode) {
        return SecurityConstants.SUPER_ADMIN_ROLE.equals(roleCode);
    }
}
