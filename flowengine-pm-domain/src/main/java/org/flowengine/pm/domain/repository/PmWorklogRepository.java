package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmWorklog;

import java.util.List;

/** pm_worklog 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmWorklogRepository {

    PmWorklog selectById(Long id);

    List<PmWorklog> selectByIds(List<Long> ids);

    List<PmWorklog> selectList(LambdaQueryWrapper<PmWorklog> wrapper);

    IPage<PmWorklog> selectPage(IPage<PmWorklog> page, LambdaQueryWrapper<PmWorklog> wrapper);

    long selectCount(LambdaQueryWrapper<PmWorklog> wrapper);

    int insert(PmWorklog entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmWorklog patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmWorklog> selectByProjectId(Long projectId);
}
