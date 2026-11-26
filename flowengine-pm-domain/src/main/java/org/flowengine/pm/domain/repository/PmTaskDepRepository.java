package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmTaskDep;

import java.util.List;

/** pm_task_dep 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmTaskDepRepository {

    PmTaskDep selectById(Long id);

    List<PmTaskDep> selectByIds(List<Long> ids);

    List<PmTaskDep> selectList(LambdaQueryWrapper<PmTaskDep> wrapper);

    IPage<PmTaskDep> selectPage(IPage<PmTaskDep> page, LambdaQueryWrapper<PmTaskDep> wrapper);

    long selectCount(LambdaQueryWrapper<PmTaskDep> wrapper);

    int insert(PmTaskDep entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmTaskDep patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmTaskDep> selectByProjectId(Long projectId);
}
