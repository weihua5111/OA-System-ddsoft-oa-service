package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmStage;

import java.util.List;

/** pm_stage 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmStageRepository {

    PmStage selectById(Long id);

    List<PmStage> selectByIds(List<Long> ids);

    List<PmStage> selectList(LambdaQueryWrapper<PmStage> wrapper);

    IPage<PmStage> selectPage(IPage<PmStage> page, LambdaQueryWrapper<PmStage> wrapper);

    long selectCount(LambdaQueryWrapper<PmStage> wrapper);

    int insert(PmStage entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmStage patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmStage> selectByProjectId(Long projectId);
}
