package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * IM SSE 推送端口（20261209 R6-2 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImSseService}。
 * 实现依赖 {@code SseEmitter} 与本机连接表，必须留在 infrastructure；
 * 这里只把应用层实际调用、且签名不含框架类型的方法抽成端口。
 *
 * <p>方法集取应用层实际调用到的最小子集：
 * {@code pushMessage(String, Map)} / {@code broadcast} / {@code broadcastGroupMessage} /
 * {@code syncGroupMembers} / {@code pushUserOnlineStatus} / {@code pushOccupyUser} /
 * {@code isUserOnline} / {@code getOnlineUsers} / {@code getStats}。
 *
 * <p>{@code createConnection} 返回 Spring 的 {@code SseEmitter}，不进端口——
 * 调用方 {@code ImTransportController} 仍注入实现类，属后续批次。
 */
public interface ImSsePort {

    /** 向指定用户的全部 SSE 连接推送一条消息。 */
    void pushMessage(String userId, Map<String, Object> message);

    /** 向本机全部 SSE 在线用户广播事件。 */
    void broadcast(String eventName, Map<String, Object> message);

    /** 向群成员广播群消息（降级通道用）。 */
    void broadcastGroupMessage(String groupId, Map<String, Object> message);

    /** 同步群成员列表到 SSE 侧的群订阅表。 */
    void syncGroupMembers(String groupId, List<String> memberIds);

    /** 推送用户在线状态变更（{@code online} / {@code offline}）。 */
    void pushUserOnlineStatus(String userId, String status);

    /** 通知 SSE 侧该用户已被 WebSocket 占线踢出。 */
    void pushOccupyUser(String userId);

    /** 该用户当前是否有 SSE 连接。 */
    boolean isUserOnline(String userId);

    /** 本机 SSE 在线用户 ID 列表。 */
    List<String> getOnlineUsers();

    /** 本机 SSE 运行统计（键值口径与实现类一致）。 */
    Map<String, Object> getStats();
}
