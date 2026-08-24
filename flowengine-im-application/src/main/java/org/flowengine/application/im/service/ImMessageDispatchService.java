package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * IM统一消息分发服务
 * 负责将已持久化的消息统一推送到实时通道、ACK、离线补偿入口。
 *
 * 说明：
 * - 业务层只关心消息已落库
 * - 分发层负责实时推送与后续扩展
 * - 未来可替换为 WebSocket / SSE / MQ / Redis Stream 等不同实现
 */
public interface ImMessageDispatchService {

    /**
     * 分发已发送消息
     */
    void dispatch(MessageDTO message);

    /**
     * 记录消息 ACK
     */
    void ack(String msgId, String userId, String status);

    /**
     * 推送离线补偿消息
     */
    void dispatchOffline(String userId, MessageDTO message);
}
