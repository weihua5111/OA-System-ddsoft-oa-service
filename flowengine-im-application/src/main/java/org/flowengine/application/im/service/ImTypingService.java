package org.flowengine.application.im.service;

import java.util.Map;

/**
 * IM 正在输入状态服务
 * <p>
 * 用于处理用户输入状态的实时通知和查询
 *
 * @author chenweihua
 * @since 2026-09-12
 */
public interface ImTypingService {

    /**
     * 开始输入（发送typing开始事件）
     *
     * @param fromUserId 发送者用户ID
     * @param toUserId   接收者用户ID（私聊）或群组ID（群聊）
     * @param sessionType 会话类型（friend/group）
     */
    void startTyping(String fromUserId, String toUserId, String sessionType);

    /**
     * 停止输入（发送typing停止事件）
     *
     * @param fromUserId 发送者用户ID
     * @param toUserId   接收者用户ID（私聊）或群组ID（群聊）
     * @param sessionType 会话类型（friend/group）
     */
    void stopTyping(String fromUserId, String toUserId, String sessionType);

    /**
     * 查询指定会话的正在输入状态
     *
     * @param userId      当前用户ID
     * @param sessionId   会话ID
     * @param sessionType 会话类型（friend/group）
     * @return 正在输入的用户ID列表
     */
    Map<String, Long> getTypingUsers(String userId, String sessionId, String sessionType);

    /**
     * 清理过期的typing状态（TTL自动清理的备用方案）
     */
    void cleanupExpiredTyping();
}
