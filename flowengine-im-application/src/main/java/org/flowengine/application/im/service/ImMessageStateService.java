package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageAckDTO;

import java.util.List;

/**
 * IM消息状态服务
 *
 * 负责：
 * - ACK 回执记录
 * - 去重判定
 * - 离线补偿记录
 * - 状态查询
 */
public interface ImMessageStateService {

    /**
     * 记录消息ACK
     */
    void ack(MessageAckDTO ack);

    /**
     * 判断消息是否已处理（用于去重）
     */
    boolean isProcessed(String msgId);

    /**
     * 标记消息已处理（用于去重）
     */
    void markProcessed(String msgId);

    /**
     * 获取待补发离线消息ID列表
     */
    List<String> listPendingOfflineMessages(String userId);
}
