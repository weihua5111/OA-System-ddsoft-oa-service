package org.flowengine.community.domain.repository.community;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 消息仓储接口
 *
 * 消息是社区用户之间的即时通讯载体
 */
public interface MessageRepository {

    /**
     * 根据ID查询消息
     */
    Optional<Map<String, Object>> findById(Long id);

    /**
     * 保存消息
     */
    Map<String, Object> save(Map<String, Object> message);

    /**
     * 查询用户收到的消息列表（分页）
     */
    List<Map<String, Object>> findReceivedMessages(String userId, int offset, int limit);

    /**
     * 查询用户发送的消息列表（分页）
     */
    List<Map<String, Object>> findSentMessages(String userId, int offset, int limit);

    /**
     * 查询与指定用户的会话消息列表（分页）
     */
    List<Map<String, Object>> findConversationMessages(String fromUserId, String toUserId, int offset, int limit);

    /**
     * 统计用户未读消息数量
     */
    int countUnreadByUserId(String userId);

    /**
     * 标记消息为已读
     */
    int markAsRead(Long id);

    /**
     * 标记与指定用户的所有消息为已读
     */
    int markConversationAsRead(String fromUserId, String toUserId);

    /**
     * 删除消息
     */
    int deleteById(Long id);

    /**
     * 撤回消息
     */
    int recallMessage(Long id);
}
