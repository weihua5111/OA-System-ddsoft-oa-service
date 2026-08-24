package org.flowengine.community.domain.repository.community;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 通知记录仓储接口
 *
 * 通知记录用于记录系统通知的发送状态和用户的阅读状态
 */
public interface NoticeRecordRepository {

    /**
     * 根据ID查询通知记录
     */
    Optional<Map<String, Object>> findById(Long id);

    /**
     * 保存通知记录
     */
    Map<String, Object> save(Map<String, Object> record);

    /**
     * 根据通知ID查询记录列表
     */
    List<Map<String, Object>> findByNoticeId(Long noticeId);

    /**
     * 根据用户ID查询记录列表（分页）
     */
    List<Map<String, Object>> findByUserId(String userId, int offset, int limit);

    /**
     * 标记记录为已读
     */
    int markAsRead(Long id);

    /**
     * 批量标记记录为已读
     */
    int batchMarkAsRead(List<Long> ids);

    /**
     * 删除记录
     */
    int deleteById(Long id);
}
