package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.dto.MessageStateDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * P0-1: 消息状态服务接口
 * <p>
 * 负责管理消息的状态转换和持久化
 * 状态转换：SENDING → SENT → DELIVERED → READ
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
public interface ImMessageStateService {

    /**
     * 消息状态枚举
     */
    enum MessageState {
        SENDING,   // 发送中
        SENT,      // 已发送
        DELIVERED, // 已送达
        READ       // 已读
    }

    /**
     * 记录消息状态变更
     *
     * @param msgId 消息ID
     * @param state 新状态
     * @param deviceId 设备ID（可选）
     * @param userId 用户ID（可选）
     * @param instanceId 实例ID（可选）
     * @return 保存后的状态DTO
     */
    MessageStateDTO recordState(String msgId, MessageState state, 
                                  String deviceId, Long userId, String instanceId);

    /**
     * 记录消息状态变更（异步版本）
     *
     * @param msgId 消息ID
     * @param state 新状态
     * @param deviceId 设备ID（可选）
     * @param userId 用户ID（可选）
     * @param instanceId 实例ID（可选）
     */
    void recordStateAsync(String msgId, MessageState state, 
                          String deviceId, Long userId, String instanceId);

    /**
     * 查询消息的最新状态
     *
     * @param msgId 消息ID
     * @return 最新状态DTO（可选）
     */
    Optional<MessageStateDTO> getLatestState(String msgId);

    /**
     * 查询消息的状态历史
     *
     * @param msgId 消息ID
     * @return 状态历史DTO列表（按时间正序）
     */
    List<MessageStateDTO> getStateHistory(String msgId);

    /**
     * 查询消息的指定状态记录
     *
     * @param msgId 消息ID
     * @param state 状态类型
     * @return 匹配的状态DTO列表
     */
    List<MessageStateDTO> getStateByType(String msgId, MessageState state);

    /**
     * 检查消息是否可以转换到指定状态
     *
     * @param msgId 消息ID
     * @param newState 新状态
     * @return 是否可以转换
     */
    boolean canTransition(String msgId, MessageState newState);

    /**
     * 批量记录消息状态
     *
     * @param messageStates 消息状态DTO列表
     * @return 保存的记录数
     */
    int batchRecordStates(List<MessageStateDTO> messageStates);

    /**
     * 删除消息的所有状态记录
     *
     * @param msgId 消息ID
     * @return 删除的记录数
     */
    int deleteMessageStates(String msgId);

    /**
     * 清理历史状态数据（定期任务调用）
     *
     * @param daysToKeep 保留天数
     * @return 清理的记录数
     */
    int cleanupOldStates(int daysToKeep);

    /**
     * 获取状态统计信息
     *
     * @return 各状态的消息数量统计
     */
    Map<MessageState, Long> getStateStatistics();

    /**
     * 消息ACK回执处理
     *
     * @param msgId 消息ID
     * @param userId 用户ID
     * @param status 回执状态
     */
    void ack(String msgId, String userId, String status);

    /**
     * P0-1: 处理客户端消息ACK（使用DTO）
     *
     * @param ackDTO ACK数据传输对象
     * @return 处理是否成功
     */
    boolean processAck(MessageAckDTO ackDTO);

    /**
     * 标记消息已处理
     *
     * @param msgId 消息ID
     */
    void markProcessed(String msgId);

    /**
     * 检查消息是否已处理
     *
     * @param msgId 消息ID
     * @return 是否已处理
     */
    boolean isProcessed(String msgId);

    /**
     * 添加待补发离线消息
     *
     * @param userId 用户ID
     * @param msgId 消息ID
     */
    void addPendingOfflineMessage(String userId, String msgId);

    /**
     * 移除待补发离线消息
     *
     * @param userId 用户ID
     * @param msgId 消息ID
     */
    void removePendingOfflineMessage(String userId, String msgId);

    /**
     * 批量移除待补发离线消息（一次 SREM 传全部成员）。
     * <p>
     * 与逐条调用 {@link #removePendingOfflineMessage(String, String)} 结果一致，
     * 区别是把 N 次 Redis 往返合并为一次。
     * </p>
     *
     * @param userId 用户ID
     * @param msgIds 消息ID集合
     */
    void removePendingOfflineMessages(String userId, java.util.Collection<String> msgIds);
}
