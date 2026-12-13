package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmMilestone;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** pm_milestone 仓储端口（M4 pm P3 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmMilestoneRepository {

    PmMilestone selectById(Long id);

    List<PmMilestone> selectByIds(List<Long> ids);

    /** 项目里程碑分页：列表不带 description 大字段，planned_date ASC */
    PageResult<PmMilestone> selectPageByProject(int pageNum, int pageSize, Long projectId);

    /** 到期窗口内未完成里程碑：project_id IN + planned_date [from,to] + actual_date IS NULL，planned_date ASC */
    List<PmMilestone> selectUpcomingWithin(Collection<Long> projectIds, LocalDate from, LocalDate to);

    int insert(PmMilestone entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmMilestone patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmMilestone> selectByProjectId(Long projectId);
}
