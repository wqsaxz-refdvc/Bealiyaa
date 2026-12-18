package com.smartpolice.system.service.impl;

import com.smartpolice.common.config.SecurityProperties;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.ServletUtils;
import com.smartpolice.system.domain.dto.LoginRequest;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.domain.vo.RouterVO;
import com.smartpolice.system.domain.vo.TokenVO;
import com.smartpolice.system.domain.vo.UserInfoVO;
import com.smartpolice.system.domain.vo.UserVO;
import com.smartpolice.system.security.TokenService;
import com.smartpolice.system.service.AuthService;
import com.smartpolice.system.service.SysLoginLogService;
import com.smartpolice.system.service.SysMenuService;
import com.smartpolice.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 认证服务。
 *
 * <p>登录流程：失败计数（Redis）→ 账号锁定判断 → 密码校验（BCrypt）→ 组装权限与数据范围
 * → 签发令牌 → 记录登录日志。失败次数与锁定时长都带过期时间，锁定自动解除。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** 账号维度登录限流：单账号在窗口期内最多允许的登录请求次数（与 IP 维度限流互为补充） */
    private static final int ACCOUNT_LOGIN_LIMIT_COUNT = 10;
    /** 账号维度登录限流窗口（秒） */
    private static final int ACCOUNT_LOGIN_LIMIT_PERIOD_SECONDS = 60;

    /** 原子地「计数 + 首次设置过期时间」，避免 INCR 与 EXPIRE 之间进程崩溃导致 key 永不过期 */
    private static final DefaultRedisScript<Long> INCREMENT_WITH_EXPIRE_SCRIPT;

    /** 账号维度滑动时间窗限流脚本，与 RateLimitAspect 的算法保持一致（清理过期 → 计数 → 写入 → 设置过期） */
    private static final DefaultRedisScript<Long> SLIDING_WINDOW_SCRIPT;

    static {
        INCREMENT_WITH_EXPIRE_SCRIPT = new DefaultRedisScript<>();
        INCREMENT_WITH_EXPIRE_SCRIPT.setScriptText("""
                local count = redis.call('INCR', KEYS[1])
                if count == 1 then
                    redis.call('EXPIRE', KEYS[1], ARGV[1])
                end
                return count
                """);
        INCREMENT_WITH_EXPIRE_SCRIPT.setResultType(Long.class);

        SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>();
        SLIDING_WINDOW_SCRIPT.setScriptText("""
                redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, ARGV[1] - ARGV[2])
                local current = redis.call('ZCARD', KEYS[1])
                if current >= tonumber(ARGV[3]) then
                    return 0
                end
                redis.call('ZADD', KEYS[1], ARGV[1], ARGV[4])
                redis.call('PEXPIRE', KEYS[1], ARGV[2])
                return 1
                """);
        SLIDING_WINDOW_SCRIPT.setResultType(Long.class);
    }

    private final SysUserService userService;
    private final SysMenuService menuService;
    private final SysLoginLogService loginLogService;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redisTemplate;
    private final SecurityProperties securityProperties;

    @Override
    public TokenVO login(LoginRequest request) {
        // 统一按小写归一化：sys_user.username 的排序规则大小写不敏感，若不归一化，
        // admin / Admin / ADMIN 会各自累计失败次数，从而绕过连续失败锁定
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        String ip = ServletUtils.getClientIp(ServletUtils.getRequest());
        String userAgent = ServletUtils.getUserAgent();
        // IP 维度限流在控制器注解上，这里补充账号维度限流，防止同一账号被多 IP 分布式撞库
        checkAccountRateLimit(username, ip, userAgent);
        String failKey = RedisKeyConstants.LOGIN_FAIL + username;

        String failCount = redisTemplate.opsForValue().get(failKey);
        int maxFail = securityProperties.getMaxLoginFail();
        if (failCount != null && Integer.parseInt(failCount) >= maxFail) {
            loginLogService.record(username, CommonConstants.FAIL, "账号已锁定", ip, userAgent);
            throw new ServiceException(ResultCode.ACCOUNT_LOCKED,
                    "密码连续错误 " + maxFail + " 次，账号已锁定 " + securityProperties.getLoginLockSeconds() / 60 + " 分钟");
        }

        SysUser user = userService.getRawByUsername(username);
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            Long count = redisTemplate.execute(INCREMENT_WITH_EXPIRE_SCRIPT, Collections.singletonList(failKey),
                    String.valueOf(securityProperties.getLoginLockSeconds()));
            long remaining = Math.max(0, maxFail - (count == null ? 1 : count));
            loginLogService.record(username, CommonConstants.FAIL, "用户名或密码错误", ip, userAgent);
            throw new ServiceException(ResultCode.LOGIN_FAILED,
                    remaining > 0 ? "用户名或密码错误，剩余可尝试 " + remaining + " 次" : "密码连续错误，账号已锁定");
        }
        if (!CommonConstants.STATUS_NORMAL.equals(user.getStatus())) {
            loginLogService.record(username, CommonConstants.FAIL, "账号已停用", ip, userAgent);
            throw new ServiceException(ResultCode.ACCOUNT_DISABLED);
        }

        redisTemplate.delete(failKey);
        LoginUser loginUser = userService.buildLoginUser(user);
        TokenVO tokens = tokenService.createTokens(loginUser);
        userService.updateLoginInfo(user.getId(), ip);
        loginLogService.record(username, CommonConstants.SUCCESS, "登录成功", ip, userAgent);
        return tokens;
    }

    /**
     * 账号维度限流：同一账号在时间窗内登录请求过多时直接拒绝，避免只靠 IP 限流被伪造头或多 IP 绕过。
     * Redis 不可用时放行（与 RateLimitAspect 一致），以免缓存故障导致正常用户无法登录。
     */
    private void checkAccountRateLimit(String username, String ip, String userAgent) {
        String key = RedisKeyConstants.RATE_LIMIT + "auth:login:account:" + username;
        long now = System.currentTimeMillis();
        try {
            Long allowed = redisTemplate.execute(SLIDING_WINDOW_SCRIPT, Collections.singletonList(key),
                    String.valueOf(now),
                    String.valueOf(ACCOUNT_LOGIN_LIMIT_PERIOD_SECONDS * 1000L),
                    String.valueOf(ACCOUNT_LOGIN_LIMIT_COUNT),
                    now + "-" + UUID.randomUUID());
            if (allowed == null || allowed == 0L) {
                loginLogService.record(username, CommonConstants.FAIL, "账号登录尝试过于频繁", ip, userAgent);
                throw new ServiceException(ResultCode.TOO_MANY_REQUESTS, "登录尝试过于频繁，请稍后再试");
            }
        } catch (DataAccessException e) {
            log.warn("账号维度登录限流不可用，本次请求放行: {}", e.getMessage());
        }
    }

    @Override
    public void logout(String accessToken) {
        tokenService.revokeAccessToken(accessToken);
    }

    @Override
    public TokenVO refresh(String refreshToken) {
        Long userId = tokenService.consumeRefreshToken(refreshToken);
        if (userId == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED, "刷新令牌已失效，请重新登录");
        }
        SysUser user = userService.getRawById(userId);
        if (user == null || !CommonConstants.STATUS_NORMAL.equals(user.getStatus())) {
            throw new ServiceException(ResultCode.UNAUTHORIZED, "账号不可用，请重新登录");
        }
        return tokenService.createTokens(userService.buildLoginUser(user));
    }

    @Override
    public UserInfoVO getInfo() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        if (loginUser == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }
        UserVO user = new UserVO();
        user.setId(loginUser.getUserId());
        user.setUsername(loginUser.getUsername());
        user.setNickName(loginUser.getNickName());
        user.setDeptId(loginUser.getDeptId());
        user.setDeptName(loginUser.getDeptName());

        UserInfoVO info = new UserInfoVO();
        info.setUser(user);
        info.setRoles(loginUser.getRoles());
        info.setPermissions(loginUser.getPermissions());
        return info;
    }

    @Override
    public List<RouterVO> getRouters() {
        return menuService.routersByUserId(SecurityUtils.getUserId());
    }
}
