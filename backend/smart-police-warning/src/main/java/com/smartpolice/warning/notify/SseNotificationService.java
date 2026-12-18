package com.smartpolice.warning.notify;

import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.util.DateUtils;
import com.smartpolice.common.util.JsonUtils;
import com.smartpolice.system.domain.vo.PushTargetVO;
import com.smartpolice.system.mapper.SysUserMapper;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SSE 实时推送服务。
 *
 * <p>按用户维护连接集合（同一账号可能打开多个标签页，每个连接都会被推送），并限制单用户与全局连接数，
 * 防止异常客户端或批量刷连接耗尽服务端线程与内存。新预警通过 {@link #pushToDept} 按责任部门批量查询
 * sys_user 与角色数据范围后推送：数据范围为「仅本人」的用户只接收本人承办（assignee_id）的预警，
 * 与列表/详情的数据可见性口径保持一致，避免越权推送。
 * 连接建立时立即发送 {@code connected} 事件，之后由 Quartz 心跳任务每 30 秒发送 {@code heartbeat} 事件保活；
 * 超时、异常、发送失败的连接都会立即从集合中移除，避免无效连接长期占用内存。</p>
 *
 * <p>并发控制：同一用户的连接集合增删统一通过 {@code emitters.compute / computeIfPresent} 原子完成，
 * 避免「先判空再 remove」与并发订阅交错导致集合被误删或计数泄漏；全局计数用 AtomicInteger 维护。</p>
 *
 * <p>推送是「尽力而为」的：任何发送异常只记录日志并清理连接，绝不影响预警落库与扫描主流程。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SseNotificationService {

    /** 事件名：连接建立成功 */
    public static final String EVENT_CONNECTED = "connected";
    /** 事件名：新预警 */
    public static final String EVENT_WARNING = "warning";
    /** 事件名：心跳 */
    public static final String EVENT_HEARTBEAT = "heartbeat";

    /**
     * 单连接超时时间 30 分钟：超时后由容器关闭连接，浏览器 EventSource 会自动重连，
     * 防止 NAT 断开等原因造成的僵死连接长期占用服务端资源。
     */
    private static final long EMITTER_TIMEOUT = 30 * 60 * 1000L;

    /** 单用户最大并发连接数（同一账号通常只需 1~2 个标签页，3 个足够且能防刷连接） */
    private static final int MAX_CONNECTIONS_PER_USER = 3;
    /** 单实例全局最大并发连接数：每个 SSE 连接都会占用一个容器线程，必须有总上限兜底 */
    private static final int MAX_CONNECTIONS_TOTAL = 500;

    private final SysUserMapper userMapper;

    /** userId -> 该用户的所有 SSE 连接（ConcurrentHashMap.newKeySet 保证并发安全） */
    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();

    /** 当前连接总数，与 emitters 中的连接同增同减，用于全局上限判断与监控 */
    private final AtomicInteger totalConnections = new AtomicInteger();

    /**
     * 建立 SSE 连接并立即下发 connected 事件。
     * 超过单用户或全局连接上限时抛出 429 业务异常，不建立连接。
     *
     * @param userId 当前登录用户 ID
     */
    public SseEmitter subscribe(Long userId) {
        if (userId == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT);
        // 先原子占用全局名额；后续登记失败或发送失败都会归还，避免计数泄漏
        if (totalConnections.incrementAndGet() > MAX_CONNECTIONS_TOTAL) {
            totalConnections.decrementAndGet();
            throw new ServiceException(ResultCode.TOO_MANY_REQUESTS, "实时推送连接数已达系统上限，请稍后重试");
        }
        try {
            emitters.compute(userId, (key, existing) -> {
                Set<SseEmitter> set = existing == null ? ConcurrentHashMap.newKeySet() : existing;
                if (set.size() >= MAX_CONNECTIONS_PER_USER) {
                    throw new ServiceException(ResultCode.TOO_MANY_REQUESTS,
                            "同一账号最多保持 " + MAX_CONNECTIONS_PER_USER + " 个实时推送连接，请关闭多余页面后重试");
                }
                set.add(emitter);
                return set;
            });
        } catch (RuntimeException e) {
            totalConnections.decrementAndGet();
            throw e;
        }

        // 完成、超时、异常、容器关闭四条路径都要把连接移出集合，防止内存泄漏
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(() -> {
            remove(userId, emitter);
            emitter.complete();
        });
        emitter.onError(e -> remove(userId, emitter));

        Map<String, Object> connected = new LinkedHashMap<>();
        connected.put("userId", userId);
        connected.put("serverTime", DateUtils.format(LocalDateTime.now()));
        try {
            emitter.send(SseEmitter.event().name(EVENT_CONNECTED).data(JsonUtils.toJson(connected)));
        } catch (IOException | IllegalStateException e) {
            remove(userId, emitter);
        }
        log.debug("SSE 连接建立 userId={} 当前连接数={}", userId, countConnections());
        return emitter;
    }

    /**
     * 按责任部门推送事件。
     *
     * @param deptId     责任部门 ID
     * @param assigneeId 预警承办人 ID（新生成的预警为空），用于过滤「仅本人」数据范围的用户
     * @param eventName  事件名
     * @param payload    推送数据
     */
    public void pushToDept(Long deptId, Long assigneeId, String eventName, Object payload) {
        if (deptId == null || payload == null) {
            return;
        }
        // 一次聚合查询拿到部门下正常用户及其数据范围类别，避免逐个用户查角色造成 N+1
        List<PushTargetVO> targets = userMapper.selectDeptPushTargets(deptId);
        if (targets.isEmpty()) {
            log.debug("责任部门[{}]没有可推送的用户", deptId);
            return;
        }
        String json = JsonUtils.toJson(payload);
        for (PushTargetVO target : targets) {
            // 数据范围「仅本人」只能看到本人承办的预警，推送口径必须与列表/详情一致
            if (Boolean.TRUE.equals(target.getSelfOnly())
                    && !Objects.equals(assigneeId, target.getUserId())) {
                continue;
            }
            pushToUser(target.getUserId(), eventName, json);
        }
    }

    /**
     * 向指定用户的全部连接推送事件；发送失败的连接立即移除，下次心跳即可感知断连。
     */
    public void pushToUser(Long userId, String eventName, String json) {
        Set<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null || userEmitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : userEmitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(json));
            } catch (IOException | IllegalStateException e) {
                closeAndRemove(userId, emitter, e);
            }
        }
    }

    /**
     * 心跳：由调度任务每 30 秒调用一次，顺带清理已断开但尚未触发回调的连接。
     */
    public void heartbeat() {
        int sent = 0;
        int removed = 0;
        Map<String, Object> beat = new LinkedHashMap<>();
        beat.put("time", DateUtils.format(LocalDateTime.now()));
        String data = JsonUtils.toJson(beat);
        for (Map.Entry<Long, Set<SseEmitter>> entry : emitters.entrySet()) {
            Long userId = entry.getKey();
            for (SseEmitter emitter : entry.getValue()) {
                try {
                    emitter.send(SseEmitter.event().name(EVENT_HEARTBEAT).data(data));
                    sent++;
                } catch (IOException | IllegalStateException e) {
                    closeAndRemove(userId, emitter, e);
                    removed++;
                }
            }
        }
        if (sent > 0 || removed > 0) {
            log.debug("SSE 心跳完成 发送={} 清理={} 当前连接数={}", sent, removed, countConnections());
        }
    }

    /** 当前在线连接总数（监控与测试用） */
    public int countConnections() {
        return totalConnections.get();
    }

    private void closeAndRemove(Long userId, SseEmitter emitter, Exception cause) {
        remove(userId, emitter);
        try {
            emitter.completeWithError(cause);
        } catch (Exception ignored) {
            // 连接已失效，完成回调失败无需处理
        }
    }

    /**
     * 原子移除连接：只有本次真正移除了集合中的 emitter 才扣减全局计数，
     * 避免 onCompletion / onError / 发送失败重复触发时计数被重复扣减。
     */
    private void remove(Long userId, SseEmitter emitter) {
        emitters.computeIfPresent(userId, (key, set) -> {
            if (set.remove(emitter)) {
                totalConnections.decrementAndGet();
            }
            return set.isEmpty() ? null : set;
        });
    }

    /** 应用关闭时主动结束所有连接，让客户端立即感知并重连到其他实例 */
    @PreDestroy
    public void shutdown() {
        for (Set<SseEmitter> set : new ArrayList<>(emitters.values())) {
            for (SseEmitter emitter : set) {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                    // 忽略关闭阶段的异常
                }
            }
        }
        emitters.clear();
        totalConnections.set(0);
    }
}
