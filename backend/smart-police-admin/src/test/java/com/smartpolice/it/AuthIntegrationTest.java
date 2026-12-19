package com.smartpolice.it;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 认证与会话撤销的集成测试。
 *
 * <p>这些行为单测测不出来：刷新令牌的「读后即删」靠 Redis Lua 脚本保证原子性，
 * 登录失败计数与锁定也都在 Redis 里，只有起真实 Redis 才验证得到。</p>
 */
class AuthIntegrationTest extends AbstractIntegrationTest {

    /** 用 officer03 做失败/锁定相关的用例，避免污染其它测试类要用的 admin */
    private static final String VICTIM = "officer03";

    @AfterEach
    void resetLoginState() {
        clearLoginFail(VICTIM);
        clearLoginFail("admin");
        clearLoginFail("auditor01");
    }

    @Test
    @DisplayName("登录返回双令牌，且会话里带角色与权限")
    void shouldLoginAndLoadSession() {
        String token = login("admin");

        ResponseEntity<JsonNode> info = get("/auth/info", token);
        assertThat(info.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode data = info.getBody().path("data");
        assertThat(data.path("user").path("username").asText()).isEqualTo("admin");
        assertThat(data.path("roles").toString()).contains("super_admin");
        assertThat(data.path("permissions").toString()).contains("*:*:*");
    }

    @Test
    @DisplayName("刷新令牌轮换：旧刷新令牌只能用一次，重放立即失效")
    void shouldRotateRefreshToken() {
        JsonNode tokens = postLogin("admin", SEED_PASSWORD).getBody().path("data");
        String refreshToken = tokens.path("refreshToken").asText();

        ResponseEntity<JsonNode> rotated = post("/auth/refresh", Map.of("refreshToken", refreshToken), null);
        assertThat(rotated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rotated.getBody().path("data").path("accessToken").asText()).isNotBlank();
        assertThat(rotated.getBody().path("data").path("refreshToken").asText()).isNotEqualTo(refreshToken);

        // 重放同一个旧刷新令牌：Lua 脚本已经把它删掉了
        ResponseEntity<JsonNode> replay = post("/auth/refresh", Map.of("refreshToken", refreshToken), null);
        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(replay.getBody().path("code").asInt()).isEqualTo(401);
    }

    @Test
    @DisplayName("登出后访问令牌与刷新令牌同时失效")
    void shouldRevokeBothTokensOnLogout() {
        JsonNode tokens = postLogin("admin", SEED_PASSWORD).getBody().path("data");
        String accessToken = tokens.path("accessToken").asText();
        String refreshToken = tokens.path("refreshToken").asText();

        assertThat(get("/auth/info", accessToken).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(post("/auth/logout", null, accessToken).getStatusCode()).isEqualTo(HttpStatus.OK);

        // 会话存在 Redis 里，删掉后 JWT 本身没过期也放行不了
        assertThat(get("/auth/info", accessToken).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(post("/auth/refresh", Map.of("refreshToken", refreshToken), null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("未登录或令牌无效时受保护接口返回 401")
    void shouldRejectAnonymous() {
        assertThat(get("/auth/info", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/auth/info", "not-a-token").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("连续 5 次密码错误后锁定，正确密码也进不来")
    void shouldLockAccountAfterMaxFailures() {
        for (int i = 0; i < 5; i++) {
            ResponseEntity<JsonNode> failed = postLogin(VICTIM, "wrong-password");
            assertThat(failed.getBody().path("code").asInt()).isEqualTo(1004);
        }

        ResponseEntity<JsonNode> locked = postLogin(VICTIM, SEED_PASSWORD);
        assertThat(locked.getBody().path("code").asInt()).isEqualTo(1005);

        // 失败计数清掉后恢复正常
        clearLoginFail(VICTIM);
        assertThat(login(VICTIM)).isNotBlank();
    }

    @Test
    @DisplayName("账号名大小写归一化：ADMIN 与 admin 共用失败计数，绕不过锁定")
    void shouldNormalizeUsernameCase() {
        for (int i = 0; i < 3; i++) {
            postLogin("OFFICER03", "wrong");
        }
        for (int i = 0; i < 2; i++) {
            postLogin("officer03", "wrong");
        }

        ResponseEntity<JsonNode> locked = postLogin("Officer03", SEED_PASSWORD);
        assertThat(locked.getBody().path("code").asInt()).isEqualTo(1005);
    }

    @Test
    @DisplayName("修改密码后旧会话立即失效，新密码可登录")
    void shouldRevokeSessionsAfterPasswordChange() {
        String oldToken = login("auditor01");

        ResponseEntity<JsonNode> changed = put("/auth/password",
                Map.of("oldPassword", SEED_PASSWORD, "newPassword", "it-test-654321"), oldToken);
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 改密会撤销该用户的全部会话
        assertThat(get("/auth/info", oldToken).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        String newToken = login("auditor01", "it-test-654321");
        assertThat(get("/auth/info", newToken).getStatusCode()).isEqualTo(HttpStatus.OK);

        // 还原密码，避免影响同一容器里的其它测试类
        ResponseEntity<JsonNode> restored = put("/auth/password",
                Map.of("oldPassword", "it-test-654321", "newPassword", SEED_PASSWORD), newToken);
        assertThat(restored.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
