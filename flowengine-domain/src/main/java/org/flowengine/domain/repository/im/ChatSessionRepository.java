package org.flowengine.domain.repository.im;

import org.flowengine.domain.model.im.aggregate.ChatSession;
import org.flowengine.domain.model.im.value.ChatType;

import java.util.List;
import java.util.Optional;

/**
 * IM 聊天会话仓储接口
 *
 * @author ChenWeihua
 */
public interface ChatSessionRepository {

    Optional<ChatSession> findById(String id);

    Optional<ChatSession> findByUserAndTarget(String userId, String toUserId, ChatType type);

    List<ChatSession> findByUserId(String userId);

    List<ChatSession> findByUserIdOrderByTopingTimeDesc(String userId);

    ChatSession save(ChatSession session);

    void deleteById(String id);

    void deleteByUserAndTarget(String userId, String toUserId, ChatType type);

    void incrementUnread(String userId, String toUserId, ChatType type);

    void clearUnread(String userId, String toUserId, ChatType type);

    List<ChatSession> findUnreadSessions(String userId);
}
