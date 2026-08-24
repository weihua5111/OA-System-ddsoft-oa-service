package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImSysMessage;

import java.util.List;
import java.util.Optional;

/**
 * IM 系统消息仓储接口（flowengine-im-domain）
 * 定义系统消息持久化操作，供领域服务使用
 *
 * @author 陈伟华
 */
public interface ImSysMessageRepository {

    /**
     * 保存系统消息
     */
    ImSysMessage save(ImSysMessage sysMessage);

    /**
     * 根据ID查询
     */
    Optional<ImSysMessage> findById(String msgId);

    /**
     * 查询用户的系统消息列表
     */
    List<ImSysMessage> findByToUserId(String toUserId);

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