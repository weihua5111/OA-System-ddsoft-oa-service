package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmIteration;

import java.util.List;

/** pm_iteration 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmIterationRepository {

    PmIteration selectById(Long id);

    List<PmIteration> selectByIds(List<Long> ids);

    List<PmIteration> selectList(LambdaQueryWrapper<PmIteration> wrapper);

    IPage<PmIteration> selectPage(IPage<PmIteration> page, LambdaQueryWrapper<PmIteration> wrapper);

    long selectCount(LambdaQueryWrapper<PmIteration> wrapper);

    int insert(PmIteration entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmIteration patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmIteration> selectByProjectId(Long projectId);
}
