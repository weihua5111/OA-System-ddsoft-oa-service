package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmTask;

import java.util.List;

/** pm_task 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmTaskRepository {

    PmTask selectById(Long id);

    List<PmTask> selectByIds(List<Long> ids);

    List<PmTask> selectList(LambdaQueryWrapper<PmTask> wrapper);

    IPage<PmTask> selectPage(IPage<PmTask> page, LambdaQueryWrapper<PmTask> wrapper);

    long selectCount(LambdaQueryWrapper<PmTask> wrapper);

    int insert(PmTask entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmTask patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 迭代关闭批量转出/回待办（iterationId 传 null 即清空）：updateWithVersion 非 null patch 写不了 NULL，故单列批量方法 */
    int reassignIteration(List<Long> taskIds, Long iterationId, String updateBy);

    List<PmTask> selectByProjectId(Long projectId);
}
