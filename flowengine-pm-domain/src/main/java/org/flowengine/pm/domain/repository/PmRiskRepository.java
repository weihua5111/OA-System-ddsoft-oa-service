package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmRisk;

import java.util.List;

/** pm_risk 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmRiskRepository {

    PmRisk selectById(Long id);

    List<PmRisk> selectByIds(List<Long> ids);

    List<PmRisk> selectList(LambdaQueryWrapper<PmRisk> wrapper);

    IPage<PmRisk> selectPage(IPage<PmRisk> page, LambdaQueryWrapper<PmRisk> wrapper);

    long selectCount(LambdaQueryWrapper<PmRisk> wrapper);

    int insert(PmRisk entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmRisk patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmRisk> selectByProjectId(Long projectId);
}
