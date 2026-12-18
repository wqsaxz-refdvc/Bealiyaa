package com.smartpolice.system.security;

import com.smartpolice.common.config.SecurityProperties;
import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.common.constant.SecurityConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.system.domain.vo.TokenVO;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 会话管理。
 *
 * <p>令牌签发后在 Redis 中登记一条以令牌 ID 为键的会话记录（值为 {@link LoginUser}）。
 * 请求鉴权时既要校验签名，也要能查到这条记录，因此登出、踢下线、令牌刷新都可以即时生效；
 * 同时鉴权不访问数据库，权限数据直接从会话中读取。</p>
 *
 * <p>为什么还需要「用户 → 会话」索引：只按 jti 存令牌时，禁用账号、改角色/部门、重置密码
 * 都找不到该用户此前的全部令牌，旧令牌里的权限快照会继续生效到过期。索引里同时记录
 * access jti 与 refresh jti，撤销时可以一次删除该用户的全部访问令牌与刷新令牌。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    /** 用户会话索引中的成员前缀：访问令牌 */
    private static final String ACCESS_MEMBER_PREFIX = "a:";
    /** 用户会话索引中的成员前缀：刷新令牌 */
    private static final String REFRESH_MEMBER_PREFIX = "r:";

    /**
     * 原子「读取并删除」脚本。
     *
     * <p>不用 Redis 6.2 才有的 GETDEL：本项目的便携版 Redis 是 5.0，命令不存在会直接报错；
     * Lua 脚本在 5.0 与 7.x 上行为一致，且单条脚本在 Redis 内是原子执行的，
     * 不会出现「两个请求都先 get 到值再各自 delete」的并发重放窗口。</p>
     */
    private static final DefaultRedisScript<Object> CONSUME_SCRIPT = new DefaultRedisScript<>(
            "local v = redis.call('GET', KEYS[1])\n"
                    + "if v then redis.call('DEL', KEYS[1]) end\n"
                    + "return v", Object.class);

    private final JwtTokenProvider jwtTokenProvider;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SecurityProperties securityProperties;

    /**
     * 为登录用户签发一对令牌，并登记会话记录与用户会话索引。
     */
    public TokenVO createTokens(LoginUser loginUser) {
        String accessToken = jwtTokenProvider.createAccessToken(loginUser.getUserId(), loginUser.getUsername());
        String refreshToken = jwtTokenProvider.createRefreshToken(loginUser.getUserId(), loginUser.getUsername());

        String accessId = jwtTokenProvider.parse(accessToken).getId();
        String refreshId = jwtTokenProvider.parse(refreshToken).getId();
        Long userId = loginUser.getUserId();
        try {
            redisTemplate.opsForValue().set(RedisKeyConstants.LOGIN_TOKEN + accessId, loginUser,
                    Duration.ofSeconds(securityProperties.getAccessTokenExpire()));
            redisTemplate.opsForValue().set(RedisKeyConstants.LOGIN_REFRESH + refreshId, userId,
                    Duration.ofSeconds(securityProperties.getRefreshTokenExpire()));
        } catch (DataAccessException e) {
            log.error("保存用户[{}]会话令牌失败: {}", userId, e.getMessage());
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "会话创建失败，请稍后重试");
        }
        registerSession(userId, accessId, refreshId);

        return new TokenVO(accessToken, refreshToken, securityProperties.getAccessTokenExpire());
    }

    /**
     * 根据访问令牌还原登录用户。令牌无效、过期、类型不符或已登出时返回 null。
     */
    public LoginUser resolveAccessToken(String token) {
        try {
            Claims claims = jwtTokenProvider.parse(token);
            if (!SecurityConstants.TOKEN_TYPE_ACCESS.equals(claims.get("type", String.class))) {
                return null;
            }
            Object cached = redisTemplate.opsForValue().get(RedisKeyConstants.LOGIN_TOKEN + claims.getId());
            return cached instanceof LoginUser loginUser ? loginUser : null;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("访问令牌无效: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 校验刷新令牌并返回其中的用户 ID，同时销毁旧的刷新令牌（刷新令牌轮换）。
     *
     * <p>消费必须原子：用 Lua 脚本一步完成「读取 + 删除」，否则同一刷新令牌并发换票时
     * 两个请求都能先 get 到值、再各自 delete，从而各换出一对新令牌。</p>
     */
    public Long consumeRefreshToken(String refreshToken) {
        try {
            Claims claims = jwtTokenProvider.parse(refreshToken);
            if (!SecurityConstants.TOKEN_TYPE_REFRESH.equals(claims.get("type", String.class))) {
                return null;
            }
            String refreshId = claims.getId();
            String key = RedisKeyConstants.LOGIN_REFRESH + refreshId;
            Object cached;
            try {
                cached = redisTemplate.execute(CONSUME_SCRIPT, Collections.singletonList(key));
            } catch (DataAccessException e) {
                log.error("消费刷新令牌时 Redis 访问异常: {}", e.getMessage());
                throw new ServiceException(ResultCode.INTERNAL_ERROR, "令牌校验失败，请稍后重试");
            }
            // Redis JSON 反序列化时小整数可能是 Integer，这里统一按 Number 取 long，避免类型判断失效
            Long userId = cached instanceof Number number ? number.longValue() : null;
            if (userId == null) {
                return null;
            }
            removeIndexMember(userId, REFRESH_MEMBER_PREFIX + refreshId);
            return userId;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("刷新令牌无效: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 销毁访问令牌对应的会话（登出）：同时撤销与之配对的刷新令牌。
     */
    public void revokeAccessToken(String token) {
        Claims claims;
        try {
            claims = jwtTokenProvider.parse(token);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("登出时令牌无效，忽略: {}", e.getMessage());
            return;
        }
        if (!SecurityConstants.TOKEN_TYPE_ACCESS.equals(claims.get("type", String.class))) {
            return;
        }
        String accessId = claims.getId();
        Long userId = parseSubject(claims.getSubject());
        try {
            // 先查配对关系再删，才能把同一会话的刷新令牌一起撤销
            Object paired = redisTemplate.opsForValue().get(RedisKeyConstants.LOGIN_TOKEN_PAIR + accessId);
            String refreshId = paired == null ? null : String.valueOf(paired);
            List<String> keys = new ArrayList<>();
            keys.add(RedisKeyConstants.LOGIN_TOKEN + accessId);
            keys.add(RedisKeyConstants.LOGIN_TOKEN_PAIR + accessId);
            if (refreshId != null) {
                keys.add(RedisKeyConstants.LOGIN_REFRESH + refreshId);
            }
            redisTemplate.delete(keys);
            if (userId != null) {
                List<String> members = new ArrayList<>();
                members.add(ACCESS_MEMBER_PREFIX + accessId);
                if (refreshId != null) {
                    members.add(REFRESH_MEMBER_PREFIX + refreshId);
                }
                redisTemplate.opsForSet().remove(RedisKeyConstants.LOGIN_USER_TOKENS + userId, members.toArray());
            }
        } catch (DataAccessException e) {
            // 撤销失败不能静默吞掉：旧令牌在过期前仍然有效，必须让调用方感知并记录错误日志
            log.error("登出撤销会话失败 accessJti={}: {}", accessId, e);
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "登出失败，请稍后重试");
        }
    }

    /**
     * 撤销指定用户的全部会话（所有访问令牌与刷新令牌），并清理用户会话索引。
     * 用于禁用/删除用户、修改用户角色或部门、重置密码、修改角色权限等需要让旧权限快照立即失效的场景。
     *
     * @param userId 用户 ID
     */
    public void revokeAllSessions(Long userId) {
        if (userId == null) {
            return;
        }
        String indexKey = RedisKeyConstants.LOGIN_USER_TOKENS + userId;
        try {
            Set<Object> members = redisTemplate.opsForSet().members(indexKey);
            List<String> keys = new ArrayList<>();
            if (members != null) {
                for (Object member : members) {
                    String value = String.valueOf(member);
                    if (value.startsWith(ACCESS_MEMBER_PREFIX)) {
                        String jti = value.substring(ACCESS_MEMBER_PREFIX.length());
                        keys.add(RedisKeyConstants.LOGIN_TOKEN + jti);
                        keys.add(RedisKeyConstants.LOGIN_TOKEN_PAIR + jti);
                    } else if (value.startsWith(REFRESH_MEMBER_PREFIX)) {
                        keys.add(RedisKeyConstants.LOGIN_REFRESH
                                + value.substring(REFRESH_MEMBER_PREFIX.length()));
                    }
                }
            }
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            redisTemplate.delete(indexKey);
        } catch (DataAccessException e) {
            // 撤销失败若被吞掉，管理员以为已踢下线但旧令牌仍然可用，属于安全漏洞；这里显式失败并记录错误
            log.error("撤销用户[{}]全部会话失败，旧令牌在过期前仍然有效", userId, e);
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "清理用户会话失败，请稍后重试");
        }
    }

    /**
     * 登记「用户 → 会话」索引与 access/refresh 配对关系。
     * 索引 TTL 取刷新令牌有效期：即使某个会话未正常登出，索引也会随最后一个令牌一起自然过期。
     */
    private void registerSession(Long userId, String accessId, String refreshId) {
        String indexKey = RedisKeyConstants.LOGIN_USER_TOKENS + userId;
        Duration ttl = Duration.ofSeconds(securityProperties.getRefreshTokenExpire());
        try {
            redisTemplate.opsForSet().add(indexKey,
                    ACCESS_MEMBER_PREFIX + accessId, REFRESH_MEMBER_PREFIX + refreshId);
            redisTemplate.expire(indexKey, ttl);
            redisTemplate.opsForValue().set(RedisKeyConstants.LOGIN_TOKEN_PAIR + accessId, refreshId, ttl);
        } catch (DataAccessException e) {
            log.error("登记用户[{}]会话索引失败，该会话将无法被批量撤销: {}", userId, e.getMessage());
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "会话登记失败，请稍后重试");
        }
    }

    /**
     * 从用户会话索引中移除单个已消费/已撤销的令牌；索引清理失败只影响后续批量撤销的完整性，
     * 不改变当前令牌已失效的事实，因此记录 warn 日志即可。
     */
    private void removeIndexMember(Long userId, String... members) {
        if (userId == null || members.length == 0) {
            return;
        }
        try {
            redisTemplate.opsForSet().remove(RedisKeyConstants.LOGIN_USER_TOKENS + userId, (Object[]) members);
        } catch (DataAccessException e) {
            log.warn("清理用户[{}]会话索引成员失败: {}", userId, e.getMessage());
        }
    }

    private Long parseSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
