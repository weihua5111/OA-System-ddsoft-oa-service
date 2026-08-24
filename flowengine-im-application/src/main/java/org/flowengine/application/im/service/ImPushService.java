package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * IM消息推送服务
 * <p>
 * 负责将已落库的消息异步推送到 Redis Stream 和 WebSocket 端点。
 * 推送失败时自动进入重试队列。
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
