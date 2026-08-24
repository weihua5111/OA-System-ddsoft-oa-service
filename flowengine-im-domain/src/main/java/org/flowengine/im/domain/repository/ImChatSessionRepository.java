package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.value.ChatType;

import java.util.List;
import java.util.Optional;

/**
 * IM 聊天会话仓储接口（flowengine-im-domain）
 * 扩展 ChatSessionRepository，提供 ImChatSession 领域聚合根的持久化操作
 *
 * @author 陈伟华
 */
public interface ImChatSessionRepository extends ChatSessionRepository {

    /**
     * 根据会话ID查询
     */
    Optional<ImChatSession> findById(String id);

    /**
     * 根据用户ID和目标用户查询会话
     */
    Optional<ImChatSession> findByUserAndTarget(String userId, String toUserId, ChatType type);

    /**
     * 查询用户所有会话列表
     */
    List<ImChatSession> findByUserId(String userId);

    /**
     * 查询用户会话列表（按置顶时间倒序）
     */
    List<ImChatSession> findByUserIdOrderByTopingTimeDesc(String userId);

    /**
     * 保存会话
     */
    ImChatSession save(ImChatSession session);

    /**
     * 查询用户未读会话列表
     */
    List<ImChatSession> findUnreadSessions(String userId);
}
