package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmChange;

import java.util.List;

/** pm_change 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmChangeRepository {

    PmChange selectById(Long id);

    List<PmChange> selectByIds(List<Long> ids);

    List<PmChange> selectList(LambdaQueryWrapper<PmChange> wrapper);

    IPage<PmChange> selectPage(IPage<PmChange> page, LambdaQueryWrapper<PmChange> wrapper);

    long selectCount(LambdaQueryWrapper<PmChange> wrapper);

    int insert(PmChange entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmChange patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmChange> selectByProjectId(Long projectId);
}
