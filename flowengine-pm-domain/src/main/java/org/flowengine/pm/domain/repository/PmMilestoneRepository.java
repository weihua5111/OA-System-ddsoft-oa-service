package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmMilestone;

import java.util.List;

/** pm_milestone 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmMilestoneRepository {

    PmMilestone selectById(Long id);

    List<PmMilestone> selectByIds(List<Long> ids);

    List<PmMilestone> selectList(LambdaQueryWrapper<PmMilestone> wrapper);

    IPage<PmMilestone> selectPage(IPage<PmMilestone> page, LambdaQueryWrapper<PmMilestone> wrapper);

    long selectCount(LambdaQueryWrapper<PmMilestone> wrapper);

    int insert(PmMilestone entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmMilestone patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmMilestone> selectByProjectId(Long projectId);
}
