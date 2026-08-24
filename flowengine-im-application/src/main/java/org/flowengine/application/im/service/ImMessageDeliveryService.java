package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * IM消息投递服务
 *
 * 负责：
 * - 统一投递入口
 * - ACK / 去重 / 离线补偿编排
 * - 将不同实时通道的差异屏蔽在应用层之下
 */
public interface ImMessageDeliveryService {

    /**
     * 投递消息
     */
    void deliver(MessageDTO message);

    /**
     * 标记已确认
     */
    void ack(String msgId, String userId, String status);
}
