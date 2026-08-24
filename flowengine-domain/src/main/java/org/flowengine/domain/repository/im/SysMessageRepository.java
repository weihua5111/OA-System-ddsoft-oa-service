package org.flowengine.domain.repository.im;

import org.flowengine.domain.model.im.aggregate.SysMessage;

import java.util.List;
import java.util.Optional;

/**
 * 系统消息仓储接口
 *
 * @author ChenWeihua
 */
public interface SysMessageRepository {

    /**
     * 保存系统消息
     */
    SysMessage save(SysMessage sysMessage);

    /**
     * 根据ID查询
     */
    Optional<SysMessage> findById(String msgId);

    /**
     * 查询用户的系统消息列表
     */
    List<SysMessage> findByToUserId(String toUserId);

    /**
     * 查询用户未读系统消息数
     */
    long countUnreadByToUserId(String toUserId);

    /**
     * 标记消息已读
     */
    void markAsRead(String msgId);

    /**
     * 标记所有消息已读
     */
    void markAllAsRead(String toUserId);

    /**
     * 删除消息
     */
    void delete(String msgId);
}
