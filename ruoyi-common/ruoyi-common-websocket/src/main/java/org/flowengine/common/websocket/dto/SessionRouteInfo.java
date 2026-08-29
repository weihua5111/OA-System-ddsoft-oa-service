package org.flowengine.common.websocket.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * WebSocket 会话路由信息（用于集群场景下跨节点推送）
 *
 * @author zendwang
 */
@Data
public class SessionRouteInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 客户端实例 ID（标签页 ID）
     */
    private String instanceId;

    /**
     * 服务器实例 ID（该连接所在的节点）
     */
    private String serverId;

    /**
     * 最后心跳时间戳（秒）
     */
    private Long lastHeartbeat;
}
