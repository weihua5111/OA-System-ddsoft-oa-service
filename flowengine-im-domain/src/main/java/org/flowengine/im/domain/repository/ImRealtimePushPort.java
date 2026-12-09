package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.value.ImGroupPushResult;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * IM 实时推送端口（20261209 R6-4 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImRealtimePushService}
 * （WS/SSE/长轮询三通道 + 集群 Pub/Sub 扇出，实现必须留在 infrastructure）。
 * 这里只抽应用层实际调用的 4 个方法，签名均不含框架类型。
 *
 * <p>方法集取应用层实际调用到的最小子集（11 个文件实测）：
 * {@code pushToUser} 9 处、{@code pushToGroupDetailed} 1 处、
 * {@code pushTypingEvent} 1 处、{@code broadcastToWebSocket} 1 处。
 * 实现类上未被应用层调用的其余方法（{@code pushToGroup} / {@code pushToUsers} /
 * {@code isOnline} / {@code getStats} / {@code onDynamicConfigChanged} /
 * {@code wireClusterLocalDeliver}）保持原样，不进端口。
 */
public interface ImRealtimePushPort {

    /**
     * 向指定用户实时投递一条消息（WS → SSE → 长轮询逐级降级）。
     *
     * @return 是否实时送达；{@code false} 表示需走离线兜底
     */
    boolean pushToUser(String userId, Map<String, Object> message);

    /**
     * 群消息实时投递（成员列表有界并行），返回送达数与需写离线队列的成员。
     */
    ImGroupPushResult pushToGroupDetailed(List<String> memberIds, Map<String, Object> message, String excludeUserId);

    /** 向本机全部 WebSocket 连接广播一条 JSON 文本，可排除部分用户。 */
    void broadcastToWebSocket(String json, Set<String> excludeUserIds);

    /** 推送「正在输入」事件。 */
    void pushTypingEvent(String toUserId, String fromUserId, String sessionType, boolean isTyping, String sessionId);
}
