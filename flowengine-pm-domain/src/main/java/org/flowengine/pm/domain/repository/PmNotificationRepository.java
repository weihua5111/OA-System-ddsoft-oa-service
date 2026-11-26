package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmNotification;

import java.util.List;

/** pm_notification 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmNotificationRepository {

    PmNotification selectById(Long id);

    List<PmNotification> selectByIds(List<Long> ids);

    List<PmNotification> selectList(LambdaQueryWrapper<PmNotification> wrapper);

    IPage<PmNotification> selectPage(IPage<PmNotification> page, LambdaQueryWrapper<PmNotification> wrapper);

    long selectCount(LambdaQueryWrapper<PmNotification> wrapper);

    int insert(PmNotification entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmNotification patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 全部已读（20261127-chenweihua）：单条 UPDATE 命中本人全部未读，避免逐条 updateById 的 N+1 写 */
    int markAllRead(Long userId, String updateBy);

    List<PmNotification> selectByProjectId(Long projectId);
}
