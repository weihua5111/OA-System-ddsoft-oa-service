package org.flowengine.common.websocket.dto;

import lombok.Data;
import org.springframework.web.socket.WebSocketSession;

import java.time.Instant;

/**
 * WebSocket 会话元数据（用于心跳检测和集群路由）
 *
 * @author zendwang
 */
@Data
public class SessionMetadata {
    /**
     * WebSocket 会话
     */
    private WebSocketSession session;

    /**
     * 最后心跳时间
     */
    private Instant lastHeartbeat;

    /**
     * 服务器实例 ID（集群场景下用于跨节点路由）
     */
    private String serverId;

    public SessionMetadata(WebSocketSession session, String serverId) {
        this.session = session;
        this.lastHeartbeat = Instant.now();
        this.serverId = serverId;
    }

    /**
     * 更新心跳时间
     */
    public void updateHeartbeat() {
        this.lastHeartbeat = Instant.now();
    }

    /**
     * 检查是否超时
     */
    public boolean isTimeout(int timeoutSeconds) {
        return Instant.now().getEpochSecond() - lastHeartbeat.getEpochSecond() > timeoutSeconds;
    }
}
