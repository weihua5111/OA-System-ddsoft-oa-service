package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmBudgetItem;

import java.util.Collection;
import java.util.List;

/** pm_budget_item 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmBudgetItemRepository {

    PmBudgetItem selectById(Long id);

    List<PmBudgetItem> selectByIds(List<Long> ids);

    /** 科目列表：project_id 等值 + create_time ASC */
    List<PmBudgetItem> selectByProjectIdOrderCreateTime(Long projectId);

    /** 多项目 BAC 汇总（报表只取 project_id/planned_amount 两列）：project_id IN */
    List<PmBudgetItem> selectPlannedAmountByProjectIds(Collection<Long> projectIds);

    int insert(PmBudgetItem entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmBudgetItem patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmBudgetItem> selectByProjectId(Long projectId);
}
