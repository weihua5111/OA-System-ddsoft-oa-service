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

    /**
     * 20260902-新增：登记一条待补发的离线消息。
     * <p>
     * 原实现里离线索引只有读方法、没有任何写入点，等价于一棵永远为空的索引——
     * 补发是否成功全靠翻日志。补上写入口后，接口层能查到「某用户当前还有哪些消息没补发出去」。
     */
    void addPendingOfflineMessage(String userId, String msgId);

    /**
     * 20260902-新增：补发成功后移除待补发记录。
     */
    void removePendingOfflineMessage(String userId, String msgId);
}
