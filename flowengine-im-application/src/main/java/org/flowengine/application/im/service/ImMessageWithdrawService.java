package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageWithdrawDTO;

/**
 * P0-1: 消息撤回服务接口
 * <p>
 * 负责处理消息撤回功能，包括权限检查、时间窗口检查、撤回状态更新等
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
public interface ImMessageWithdrawService {

    /**
     * 撤回消息
     *
     * @param withdrawDTO 撤回请求DTO
     * @return 是否撤回成功
     */
    boolean withdrawMessage(MessageWithdrawDTO withdrawDTO);

    /**
     * 检查消息是否可以撤回
     *
     * @param msgId 消息ID
     * @param userId 用户ID
     * @return 是否可以撤回
     */
    boolean canWithdraw(String msgId, Long userId);

    /**
     * 检查消息是否在撤回时间窗口内
     *
     * @param msgId 消息ID
     * @return 是否在时间窗口内
     */
    boolean isWithinWithdrawWindow(String msgId);

    /**
     * 检查用户是否有撤回权限
     *
     * @param msgId 消息ID
     * @param userId 用户ID
     * @return 是否有撤回权限
     */
    boolean hasWithdrawPermission(String msgId, Long userId);

    /**
     * 获取消息的撤回时间窗口（秒）
     *
     * @param msgId 消息ID
     * @return 撤回时间窗口（秒）
     */
    int getWithdrawWindow(String msgId);

    /**
     * 检查消息是否已被撤回
     *
     * @param msgId 消息ID
     * @return 是否已被撤回
     */
    boolean isWithdrawn(String msgId);
}
