package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;

import java.util.List;

/** pm_daily_snapshot 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmDailySnapshotRepository {

    PmDailySnapshot selectById(Long id);

    List<PmDailySnapshot> selectByIds(List<Long> ids);

    List<PmDailySnapshot> selectList(LambdaQueryWrapper<PmDailySnapshot> wrapper);

    IPage<PmDailySnapshot> selectPage(IPage<PmDailySnapshot> page, LambdaQueryWrapper<PmDailySnapshot> wrapper);

    long selectCount(LambdaQueryWrapper<PmDailySnapshot> wrapper);

    int insert(PmDailySnapshot entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmDailySnapshot patch);

    List<PmDailySnapshot> selectByProjectId(Long projectId);
}
