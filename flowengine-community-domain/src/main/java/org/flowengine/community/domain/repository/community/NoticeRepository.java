package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Notice;

import java.util.List;
import java.util.Optional;

/**
 * 通知仓储接口
 */
public interface NoticeRepository {

    /**
     * 根据ID查询通知
     */
    Optional<Notice> findById(Long id);

    /**
     * 保存通知
     */
    Notice save(Notice notice);

    /**
     * 根据用户ID查询通知列表（分页）
     */
    List<Notice> findByUserId(String userId, String isRead, int offset, int limit);

    /**
     * 统计用户通知数量
     */
    int countByUserId(String userId, String isRead);

    /**
     * 查询用户未读通知数量
     */
    int countUnreadByUserId(String userId);

    /**
     * 批量标记通知为已读
     */
    int batchMarkAsRead(List<Long> ids);

    /**
     * 删除通知
     */
    int deleteById(Long id);
}
