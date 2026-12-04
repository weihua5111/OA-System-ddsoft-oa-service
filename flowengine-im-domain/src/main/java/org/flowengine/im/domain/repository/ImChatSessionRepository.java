package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.value.ChatType;

import java.util.List;
import java.util.Optional;

/**
 * IM 聊天会话仓储接口（flowengine-im-domain）
 * 扩展 ChatSessionRepository，提供 ImChatSession 领域聚合根的持久化操作
 *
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

    /**
     * 按用户清空聊天记录 —— 给该用户在这一会话上的行盖时间水印。
     * <p>
     * 消息行是收发双方/全群共享的，不能因为一个人清空就去软删大家的记录，
     * 所以这里只写 im_session.clear_time，由消息读取侧按查看者过滤。
     *
     * @return 会话行不存在时返回 false（此时该用户在这一会话里本来就没有可见记录）
     */
    boolean markCleared(String userId, String toUserId, ChatType type);

    /**
     * 20261204-chenweihua：把会话未读数覆写为指定值（可视即已读按「剩余未读」回写）。
     * <p>
     * 与 clearUnread 的区别：那是整体归零，这里只减掉用户真正看到的那几条后的剩余量。
     *
     * @param unreadCount 剩余未读条数（<0 按 0 处理）
     */
    void setUnread(String userId, String toUserId, ChatType type, int unreadCount);
}
