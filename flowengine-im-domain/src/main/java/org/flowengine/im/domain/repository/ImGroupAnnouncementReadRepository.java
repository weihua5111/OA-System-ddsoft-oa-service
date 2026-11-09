package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * 群公告已读记录Repository。
 *
 * @author 陈伟华
 * @date 2026-11-09
 */
public interface ImGroupAnnouncementReadRepository {

    /**
     * 标记已读。幂等：同一用户同一公告重复调用不会产生第二条记录，也不会报错。
     *
     * @param announcementId 公告ID
     * @param groupId        群ID
     * @param userId         用户ID
     * @param tenantId       租户编号
     */
    void markRead(String announcementId, String groupId, String userId, String tenantId);

    /**
     * 当前用户在该群已读的公告ID列表（列表页一次查询，避免逐条判断的 N+1）。
     */
    List<String> findReadAnnouncementIds(String groupId, String userId);

    /**
     * 统计该群每个公告的已读人数（公告ID → 已读人数），供列表展示。
     */
    Map<String, Long> countReadByGroupId(String groupId);
}
