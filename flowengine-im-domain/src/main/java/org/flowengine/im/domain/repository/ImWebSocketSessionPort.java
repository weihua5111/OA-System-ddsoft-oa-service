package org.flowengine.im.domain.repository;

import java.util.Map;
import java.util.Set;

/**
 * IM WebSocket 会话注册表端口（20261209 R6-2 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法；
 * {@code register} / {@code unregister} / {@code get} 的入参与返回值是 Spring 的
 * {@code WebSocketSession}，不进端口——调用方 {@code ImWebSocketHandler} /
 * {@code ImMessageReliabilityService} / {@code ImMqttService} 仍注入实现类，属后续批次。
 */
public interface ImWebSocketSessionPort {

    /** 本机当前 WebSocket 连接总数。 */
    int onlineCount();

    /** 本机在线用户 ID 集合（只读视图）。 */
    Set<String> onlineUserIds();

    /** 该用户当前是否有 WebSocket 连接。 */
    boolean isOnline(String userId);

    /** 心跳/活跃时续期集群 presence。 */
    void refreshPresence(String userId);

    /**
     * 向该用户的 WebSocket 连接发送一条 JSON 文本。
     *
     * @return 是否至少投递到一条连接
     */
    boolean send(String userId, String json);

    /** 本机 WebSocket 运行统计（键值口径与实现类一致）。 */
    Map<String, Object> getStats();
}
