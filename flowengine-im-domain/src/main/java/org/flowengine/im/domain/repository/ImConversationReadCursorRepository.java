package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImConversationReadCursor;

import java.util.Optional;

/**
 * 会话读游标仓储接口
 * 
 * @author ChenWeihua
 * @date 2026-09-12
 */
public interface ImConversationReadCursorRepository {

    /**
     * 查询用户的会话读游标
     */
    Optional<ImConversationReadCursor> findByUserAndSession(Long userId, String sessionId);

    /**
     * 更新会话读游标
     */
    void updateCursor(Long userId, String sessionId, Long conversationSeq, String msgId);

    /**
     * 创建会话读游标
     */
    ImConversationReadCursor create(ImConversationReadCursor cursor);

    /**
     * 查询用户在会话中的未读消息数量
     */
    long countUnreadMessages(Long userId, String sessionId);
}
