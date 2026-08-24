package org.flowengine.oaproject.task.application.ws;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.TextMessage;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * 实时协同会话注册表（B-P3-04）
 *
 * <p>按任务ID维护在线会话集合，提供加入/离开与广播能力；内存态、单机部署足够，
 * 不做跨节点消息分发（后续如多实例可替换为 Redis 发布订阅，接口保持不变）。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class CollabTaskWsSessionRegistry {

    /** taskId -> 在线会话集合 */
    private final Map<String, List<WebSocketSession>> taskSessions = new ConcurrentHashMap<>();

    /** 会话附加属性键：当前订阅的任务ID */
    public static final String ATTR_TASK_ID = "collabTaskId";

    /**
     * 将会话加入某任务订阅。
     */
    public void join(String taskId, WebSocketSession session) {
        session.getAttributes().put(ATTR_TASK_ID, taskId);
        taskSessions.computeIfAbsent(taskId, k -> new CopyOnWriteArrayList<>()).add(session);
    }

    /**
     * 使会话离开其订阅的任务；返回原订阅任务ID（无则 null）。
     */
    public String leave(WebSocketSession session) {
        Object attr = session.getAttributes().get(ATTR_TASK_ID);
        if (attr != null) {
            String taskId = String.valueOf(attr);
            List<WebSocketSession> sessions = taskSessions.get(taskId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    taskSessions.remove(taskId);
                }
            }
            session.getAttributes().remove(ATTR_TASK_ID);
            return taskId;
        }
        return null;
    }

    /**
     * 向某任务除 sender 外的所有在线会话广播消息。
     */
    public void broadcast(String taskId, String payload, WebSocketSession sender) {
        List<WebSocketSession> sessions = taskSessions.get(taskId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession s : sessions) {
            if (s.equals(sender) || !s.isOpen()) {
                continue;
            }
            try {
                synchronized (s) {
                    s.sendMessage(new TextMessage(payload));
                }
            } catch (IOException e) {
                // 发送失败视为该会话已失效，惰性移除
                sessions.remove(s);
            }
        }
    }

    /**
     * 查询某任务当前在线会话数。
     */
    public int onlineCount(String taskId) {
        List<WebSocketSession> sessions = taskSessions.get(taskId);
        return sessions == null ? 0 : sessions.size();
    }

    /**
     * 查询某任务在线会话列表（用于 presence 同步）。
     */
    public List<WebSocketSession> onlineSessions(String taskId) {
        List<WebSocketSession> sessions = taskSessions.get(taskId);
        return sessions == null ? List.of()
                : sessions.stream().filter(WebSocketSession::isOpen).collect(Collectors.toList());
    }
}