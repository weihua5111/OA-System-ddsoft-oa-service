package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmBaseline;

import java.util.List;

/** pm_baseline 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmBaselineRepository {

    PmBaseline selectById(Long id);

    List<PmBaseline> selectByIds(List<Long> ids);

    List<PmBaseline> selectList(LambdaQueryWrapper<PmBaseline> wrapper);

    IPage<PmBaseline> selectPage(IPage<PmBaseline> page, LambdaQueryWrapper<PmBaseline> wrapper);

    long selectCount(LambdaQueryWrapper<PmBaseline> wrapper);

    int insert(PmBaseline entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmBaseline patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmBaseline> selectByProjectId(Long projectId);
}
