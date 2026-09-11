package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * IM 消息推送门面（业务主路径）。
 * <p>
 * 实现见 {@code ImPushServiceImpl}：统一委托 {@code ImRealtimePushService}
 * （WebSocket + SSE + Polling + 集群桥），失败写离线队列。
 * <p>
 * 勿与 infrastructure 包下已废弃的同名 {@code ImPushService}（遗留 Pub/Sub）混淆。
 *
 * @author FlowEngine
 * @date 2026-08-07
 */
public interface ImPushService {

    /**
     * 异步推送消息到 Redis Stream
     *
     * @param toUserId  接收者用户ID
     * @param msgId     消息ID
     * @param content   消息内容
     */
    void pushToStreamAsync(String toUserId, String msgId, String content);

    /**
     * 异步推送消息到 WebSocket 端点
     *
     * @param message 消息DTO
     */
    void pushToWebSocketAsync(MessageDTO message);

    /**
     * 异步执行完整推送（事务提交后调用，避免阻塞发信线程）。
     * <p>
     * 群聊走有界并行 fan-out；私聊单通道投递；失败写离线队列。
     */
    void pushWithFallbackAsync(MessageDTO message, String toUserId);

    /**
     * 执行完整推送流程（Stream + 实时通道）
     * <p>
     * 推送失败时自动补偿离线消息。同步方法，供测试或已在异步上下文中的调用方使用。
     *
     * @param message     消息DTO
     * @param toUserId    接收者用户ID（群聊时为 groupId）
     */
    void pushWithFallback(MessageDTO message, String toUserId);
}
