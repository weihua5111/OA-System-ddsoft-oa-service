package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageReadReceiptDTO;

import java.util.List;
import java.util.Map;

/**
 * P0-1: 消息已读回执服务接口
 * <p>
 * 负责处理消息已读回执功能，包括已读状态更新、已读用户统计、已读时间记录等
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
public interface ImMessageReadReceiptService {

    /**
     * 标记消息为已读
     *
     * @param readReceiptDTO 已读回执DTO
     * @return 是否标记成功
     */
    boolean markAsRead(MessageReadReceiptDTO readReceiptDTO);

    /**
     * 批量标记消息为已读
     *
     * @param readReceiptDTOList 已读回执DTO列表
     * @return 成功标记的数量
     */
    int batchMarkAsRead(List<MessageReadReceiptDTO> readReceiptDTOList);

    /**
     * 获取消息的已读用户列表
     *
     * @param msgId 消息ID
     * @return 已读用户ID列表
     */
    List<Long> getReadUserIds(String msgId);

    /**
     * 获取消息的已读数量
     *
     * @param msgId 消息ID
     * @return 已读数量
     */
    int getReadCount(String msgId);

    /**
     * 获取消息的最后已读时间
     *
     * @param msgId 消息ID
     * @return 最后已读时间
     */
    java.time.LocalDateTime getLastReadTime(String msgId);

    /**
     * 检查用户是否已读消息
     *
     * @param msgId 消息ID
     * @param userId 用户ID
     * @return 是否已读
     */
    boolean isReadByUser(String msgId, Long userId);

    /**
     * 获取会话的已读统计信息
     *
     * @param sessionId 会话ID
     * @return 消息ID到已读数量的映射
     */
    Map<String, Integer> getSessionReadStatistics(String sessionId);

    /**
     * 清理已读回执数据（定期任务调用）
     *
     * @param daysToKeep 保留天数
     * @return 清理的记录数
     */
    int cleanupOldReadReceipts(int daysToKeep);
}
