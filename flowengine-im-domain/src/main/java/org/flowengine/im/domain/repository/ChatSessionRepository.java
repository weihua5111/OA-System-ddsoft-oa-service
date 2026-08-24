package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.value.ChatType;

import java.util.List;
import java.util.Optional;

/**
 * IM 聊天会话仓储接口
 *
 * @author ChenWeihua
 */
public interface ChatSessionRepository {

    Optional<ImChatSession> findById(String id);

    Optional<ImChatSession> findByUserAndTarget(String userId, String toUserId, ChatType type);

    List<ImChatSession> findByUserId(String userId);

    List<ImChatSession> findByUserIdOrderByTopingTimeDesc(String userId);

    ImChatSession save(ImChatSession session);

    void deleteById(String id);

    void deleteByUserAndTarget(String userId, String toUserId, ChatType type);

    void incrementUnread(String userId, String toUserId, ChatType type);

    void clearUnread(String userId, String toUserId, ChatType type);

    List<ImChatSession> findUnreadSessions(String userId);
}
