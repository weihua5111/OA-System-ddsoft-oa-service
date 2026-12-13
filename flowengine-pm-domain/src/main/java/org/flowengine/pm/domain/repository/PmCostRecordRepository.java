package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmCostRecord;

import java.util.Collection;
import java.util.List;

/** pm_cost_record 仓储端口（M4 pm P3 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmCostRecordRepository {

    PmCostRecord selectById(Long id);

    List<PmCostRecord> selectByIds(List<Long> ids);

    /** 项目费用分页：cost_date DESC + create_time DESC */
    PageResult<PmCostRecord> selectPageByProject(int pageNum, int pageSize, Long projectId);

    /** 单项目 AC 汇总（只取 subject/amount 两列，含红冲负数） */
    List<PmCostRecord> selectSubjectAmountsByProjectId(Long projectId);

    /** 多项目 AC 汇总（只取 project_id/amount 两列）：project_id IN，空集合短路 */
    List<PmCostRecord> selectProjectAmountsByProjectIds(Collection<Long> projectIds);

    int insert(PmCostRecord entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmCostRecord patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmCostRecord> selectByProjectId(Long projectId);
}
