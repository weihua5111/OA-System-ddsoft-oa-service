package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;

import java.util.List;

/** pm_budget_item 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmBudgetItemRepository {

    PmBudgetItem selectById(Long id);

    List<PmBudgetItem> selectByIds(List<Long> ids);

    List<PmBudgetItem> selectList(LambdaQueryWrapper<PmBudgetItem> wrapper);

    IPage<PmBudgetItem> selectPage(IPage<PmBudgetItem> page, LambdaQueryWrapper<PmBudgetItem> wrapper);

    long selectCount(LambdaQueryWrapper<PmBudgetItem> wrapper);

    int insert(PmBudgetItem entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmBudgetItem patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmBudgetItem> selectByProjectId(Long projectId);
}
