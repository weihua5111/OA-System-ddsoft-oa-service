package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmNotification;

import java.util.List;

/** pm_notification 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmNotificationRepository {

    PmNotification selectById(Long id);

    List<PmNotification> selectByIds(List<Long> ids);

    /** 本人通知分页：user_id 等值 + isRead 可选，create_time DESC */
    PageResult<PmNotification> selectPageByUserId(int pageNum, int pageSize, Long userId, String isRead);

    /** 未读计数（铃铛/我的工作台共用）：user_id + is_read 等值 */
    long countByUserIdAndIsRead(Long userId, String isRead);

    /** 当日同对象同事件已发键集：target_type 等值 + event_type IN + create_time >= 当日零点 */
    List<PmNotification> selectSentTodayByTargetTypeAndEventTypes(String targetType, List<String> eventTypes);

    int insert(PmNotification entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmNotification patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 全部已读（：单条 UPDATE 命中本人全部未读，避免逐条 updateById 的 N+1 写 */
    int markAllRead(Long userId, String updateBy);

    List<PmNotification> selectByProjectId(Long projectId);
}
