package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmStakeholder;

import java.util.List;

/** pm_stakeholder 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmStakeholderRepository {

    PmStakeholder selectById(Long id);

    List<PmStakeholder> selectByIds(List<Long> ids);

    List<PmStakeholder> selectList(LambdaQueryWrapper<PmStakeholder> wrapper);

    IPage<PmStakeholder> selectPage(IPage<PmStakeholder> page, LambdaQueryWrapper<PmStakeholder> wrapper);

    long selectCount(LambdaQueryWrapper<PmStakeholder> wrapper);

    int insert(PmStakeholder entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmStakeholder patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmStakeholder> selectByProjectId(Long projectId);
}
