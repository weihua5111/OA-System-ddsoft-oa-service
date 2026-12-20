package org.flowengine.common.websocket.holder;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.websocket.dto.SessionMetadata;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocketSession 用于保存当前所有在线的会话信息（按用户 + 标签页实例多连接）
 *
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class WebSocketSessionHolder {

    /**
     * userId -> (instanceId -> SessionMetadata)
     */
    private static final Map<Long, ConcurrentHashMap<String, SessionMetadata>> USER_SESSION_MAP = new ConcurrentHashMap<>();

    /**
     * 将 WebSocket 会话加入映射；同一 userId + instanceId 仅保留最新一条，并关闭被替换的旧连接。
     *
     * @param userId     用户 ID
     * @param instanceId 标签页实例 ID（握手阶段写入 attributes）
     * @param session    WebSocket 会话
     * @param serverId   服务器实例 ID（集群场景下用于跨节点路由）
     */
    public static void addSession(Long userId, String instanceId, WebSocketSession session, String serverId) {
        if (userId == null || instanceId == null || instanceId.isBlank() || session == null) {
            return;
        }
        USER_SESSION_MAP.compute(userId, (k, inner) -> {
            ConcurrentHashMap<String, SessionMetadata> map = inner == null ? new ConcurrentHashMap<>() : inner;
            SessionMetadata previous = map.put(instanceId, new SessionMetadata(session, serverId));
            if (previous != null && previous.getSession() != session) {
                try {
                    if (previous.getSession().isOpen()) {
                        previous.getSession().close(CloseStatus.GOING_AWAY);
                    }
                } catch (Exception ignored) {
                }
            }
            return map;
        });
    }

    /**
     * 从映射中移除指定用户、指定实例的会话（不主动 close，供连接已关闭后的清理）
     */
    public static void removeSession(Long userId, String instanceId) {
        if (userId == null || instanceId == null || instanceId.isBlank()) {
            return;
        }
        ConcurrentHashMap<String, SessionMetadata> inner = USER_SESSION_MAP.get(userId);
        if (inner == null) {
            return;
        }
        inner.remove(instanceId);
        if (inner.isEmpty()) {
            USER_SESSION_MAP.remove(userId, inner);
        }
    }

    /**
     * 获取某用户当前节点上全部在线会话（可能为多个标签页）
     */
    public static List<WebSocketSession> getSessionsForUser(Long userId) {
        if (userId == null) {
            return List.of();
        }
        ConcurrentHashMap<String, SessionMetadata> inner = USER_SESSION_MAP.get(userId);
        if (inner == null || inner.isEmpty()) {
            return List.of();
        }
        return Collections.unmodifiableList(
            inner.values().stream()
                .map(SessionMetadata::getSession)
                .toList()
        );
    }

    /**
     * 获取某用户的会话元数据（包含心跳和 serverId）
     */
    public static List<SessionMetadata> getSessionMetadataForUser(Long userId) {
        if (userId == null) {
            return List.of();
        }
        ConcurrentHashMap<String, SessionMetadata> inner = USER_SESSION_MAP.get(userId);
        if (inner == null || inner.isEmpty()) {
            return List.of();
        }
        return Collections.unmodifiableList(new ArrayList<>(inner.values()));
    }

    /**
     * 更新心跳时间
     */
    public static void updateHeartbeat(Long userId, String instanceId) {
        if (userId == null || instanceId == null) {
            return;
        }
        ConcurrentHashMap<String, SessionMetadata> inner = USER_SESSION_MAP.get(userId);
        if (inner != null) {
            SessionMetadata metadata = inner.get(instanceId);
            if (metadata != null) {
                metadata.updateHeartbeat();
            }
        }
    }

    /**
     * 清理超时连接
     * 增强：记录超时统计
     */
    public static int cleanTimeoutSessions(int timeoutSeconds) {
        int cleaned = 0;
        for (Map.Entry<Long, ConcurrentHashMap<String, SessionMetadata>> userEntry : USER_SESSION_MAP.entrySet()) {
            Long userId = userEntry.getKey();
            ConcurrentHashMap<String, SessionMetadata> inner = userEntry.getValue();
            List<String> toRemove = new ArrayList<>();
            
            for (Map.Entry<String, SessionMetadata> entry : inner.entrySet()) {
                SessionMetadata metadata = entry.getValue();
                if (metadata.isTimeout(timeoutSeconds) || !metadata.getSession().isOpen()) {
                    toRemove.add(entry.getKey());
                    try {
                        if (metadata.getSession().isOpen()) {
                            metadata.getSession().close(CloseStatus.GOING_AWAY);
                        }
                    } catch (Exception e) {
                        log.warn("关闭超时会话失败: userId={}, instanceId={}, error={}", 
                            userId, entry.getKey(), e.getMessage());
                    }
                }
            }
            
            for (String instanceId : toRemove) {
                inner.remove(instanceId);
                cleaned++;
                WebSocketMonitor.recordHeartbeatTimeout();
                log.info("清理超时会话: userId={}, instanceId={}", userId, instanceId);
            }
            
            if (inner.isEmpty()) {
                USER_SESSION_MAP.remove(userId, inner);
            }
        }
        return cleaned;
    }

    /**
     * 兼容旧调用：返回该用户任意一个会话（不建议用于推送，请使用 {@link #getSessionsForUser(Long)}）
     */
    public static WebSocketSession getSessions(Long sessionKey) {
        List<WebSocketSession> list = getSessionsForUser(sessionKey);
        return list.isEmpty() ? null : list.getFirst();
    }

    /**
     * 仍返回「至少有一条连接」的用户 ID 集合
     */
    public static Set<Long> getSessionsAll() {
        return USER_SESSION_MAP.keySet();
    }

    /**
     * 本机公共 WS 连接总数（按连接计，不按用户计）。
     *
     * <p>20261219-chenweihua：容量预警要的是连接数口径——同一用户开多个标签页就是多条连接，
     * {@link #getSessionsAll()} 给的是用户数，直接拿来当连接数会低估一半。
     * 这里直接数映射条目，不依赖 {@code WebSocketMonitor} 的增减计数（后者在连接被替换、
     * 超时清理等路径上可能漂移）。</p>
     */
    public static int totalConnections() {
        int total = 0;
        for (ConcurrentHashMap<String, SessionMetadata> inner : USER_SESSION_MAP.values()) {
            total += inner.size();
        }
        return total;
    }

    public static Boolean existSession(Long sessionKey) {
        ConcurrentHashMap<String, SessionMetadata> inner = USER_SESSION_MAP.get(sessionKey);
        return inner != null && !inner.isEmpty();
    }
}
