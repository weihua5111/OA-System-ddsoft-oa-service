package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmProgram;

import java.util.List;

/** pm_program 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmProgramRepository {

    PmProgram selectById(Long id);

    List<PmProgram> selectByIds(List<Long> ids);

    List<PmProgram> selectList(LambdaQueryWrapper<PmProgram> wrapper);

    IPage<PmProgram> selectPage(IPage<PmProgram> page, LambdaQueryWrapper<PmProgram> wrapper);

    long selectCount(LambdaQueryWrapper<PmProgram> wrapper);

    int insert(PmProgram entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmProgram patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
