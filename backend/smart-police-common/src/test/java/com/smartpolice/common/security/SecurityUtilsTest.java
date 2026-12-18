package com.smartpolice.common.security;

import com.smartpolice.common.exception.ServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 数据权限后置校验测试。
 * <p>列表查询的过滤由 {@code DataScopeHandler} 在 SQL 层完成，这里覆盖的是「按 ID 访问」的第二道防线：
 * 详情、修改、删除拿不到 SQL 可改写，必须在业务层复核，且口径要与列表一致。</p>
 */
class SecurityUtilsTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void login(Long userId, String username, Long deptId, String dataScope, boolean admin, Set<Long> deptIds) {
        LoginUser user = new LoginUser();
        user.setUserId(userId);
        user.setUsername(username);
        user.setDeptId(deptId);
        user.setDataScope(dataScope);
        user.setAdmin(admin);
        user.setStatus("0");
        user.setDataScopeDeptIds(deptIds);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @Test
    @DisplayName("超级管理员与「全部」范围不受部门限制")
    void shouldPassForAdminAndFullScope() {
        login(1L, "admin", 1L, "1", true, Set.of(1L));
        assertThatCode(() -> SecurityUtils.assertDeptVisible(999L)).doesNotThrowAnyException();
        assertThatCode(() -> SecurityUtils.assertCreatorVisible(999L, "someone")).doesNotThrowAnyException();

        login(2L, "director", 2L, "1", false, Set.of(2L));
        assertThatCode(() -> SecurityUtils.assertDeptVisible(999L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("「本部门」范围：同部门通过，跨部门拒绝")
    void shouldRejectOtherDeptForDeptScope() {
        login(3L, "officer01", 2L, "2", false, Set.of(2L));

        assertThatCode(() -> SecurityUtils.assertDeptVisible(2L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> SecurityUtils.assertDeptVisible(3L))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("无权访问");
    }

    @Test
    @DisplayName("「本部门及下级」范围按部门集合判断")
    void shouldUseDeptIdSetForSubDeptScope() {
        login(4L, "cd_director", 2L, "3", false, Set.of(2L, 21L, 22L));

        assertThatCode(() -> SecurityUtils.assertDeptVisible(22L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> SecurityUtils.assertDeptVisible(3L)).isInstanceOf(ServiceException.class);
    }

    @Test
    @DisplayName("「仅本人」范围：按创建人复核，别人创建的记录拒绝")
    void shouldRejectOtherCreatorForSelfScope() {
        login(5L, "officer01", 2L, "4", false, Set.of(2L));

        assertThatCode(() -> SecurityUtils.assertCreatorVisible(2L, "officer01")).doesNotThrowAnyException();
        assertThatThrownBy(() -> SecurityUtils.assertCreatorVisible(2L, "officer02"))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("他人经办或创建");
        assertThatThrownBy(() -> SecurityUtils.assertCreatorVisible(2L, null))
                .isInstanceOf(ServiceException.class);
    }

    @Test
    @DisplayName("「仅本人」范围：按承办人复核")
    void shouldRejectOtherHandlerForSelfScope() {
        login(6L, "officer01", 2L, "4", false, Set.of(2L));

        assertThatCode(() -> SecurityUtils.assertHandlerVisible(2L, 6L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> SecurityUtils.assertHandlerVisible(2L, 7L))
                .isInstanceOf(ServiceException.class);
        // 未派警的记录承办人为空，「仅本人」范围下同样不可见，与列表口径一致
        assertThatThrownBy(() -> SecurityUtils.assertHandlerVisible(2L, null))
                .isInstanceOf(ServiceException.class);
    }

    @Test
    @DisplayName("非「仅本人」范围不做归属判断，同部门他人记录可访问")
    void shouldNotCheckOwnerForWiderScope() {
        login(7L, "cd_director", 2L, "3", false, Set.of(2L, 21L));

        assertThatCode(() -> SecurityUtils.assertCreatorVisible(2L, "officer02")).doesNotThrowAnyException();
        assertThatCode(() -> SecurityUtils.assertHandlerVisible(21L, 99L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("归属判断不能绕过部门校验")
    void shouldStillCheckDeptBeforeOwner() {
        login(8L, "officer01", 2L, "4", false, Set.of(2L));

        assertThatThrownBy(() -> SecurityUtils.assertCreatorVisible(3L, "officer01"))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("无权访问该部门");
    }
}
