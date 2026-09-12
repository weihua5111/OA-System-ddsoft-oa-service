package org.flowengine.application.im.service;

import org.flowengine.im.domain.model.aggregate.ImConversationReadCursor;

import java.util.Optional;

/**
 * 会话读游标应用服务
 * 
 * @author ChenWeihua
 * @date 2026-09-12
 */
public interface ImConversationReadCursorService {

    /**
     * 更新用户在会话中的读游标
     */
    void updateReadCursor(Long userId, String sessionId, Long conversationSeq, String msgId);

    /**
     * 获取用户在会话中的读游标
     */
    Optional<ImConversationReadCursor> getReadCursor(Long userId, String sessionId);

    /**
     * 获取用户在会话中的未读消息数量
     */
    long getUnreadCount(Long userId, String sessionId);

    /**
     * 标记消息已读（更新读游标）
     */
    void markMessageAsRead(Long userId, String sessionId, Long conversationSeq, String msgId);
}
