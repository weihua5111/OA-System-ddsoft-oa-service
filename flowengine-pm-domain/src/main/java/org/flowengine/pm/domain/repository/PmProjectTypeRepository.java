package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmProjectType;

import java.util.List;

/** pm_project_type 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmProjectTypeRepository {

    PmProjectType selectById(Long id);

    List<PmProjectType> selectByIds(List<Long> ids);

    List<PmProjectType> selectList(LambdaQueryWrapper<PmProjectType> wrapper);

    IPage<PmProjectType> selectPage(IPage<PmProjectType> page, LambdaQueryWrapper<PmProjectType> wrapper);

    long selectCount(LambdaQueryWrapper<PmProjectType> wrapper);

    int insert(PmProjectType entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmProjectType patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
