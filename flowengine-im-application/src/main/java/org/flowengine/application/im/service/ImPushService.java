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
     * 执行完整推送流程（Stream + WebSocket）
     * <p>
     * 推送失败时自动补偿离线消息
     *
     * @param message     消息DTO
     * @param toUserId    接收者用户ID
     */
    void pushWithFallback(MessageDTO message, String toUserId);
}
