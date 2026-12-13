package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmRisk;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** pm_risk 仓储端口（M4 pm P3 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmRiskRepository {

    PmRisk selectById(Long id);

    List<PmRisk> selectByIds(List<Long> ids);

    /** 项目风险分页：排除触发条件长文本（description 保留为列表主展示列），status/level 可选，create_time DESC */
    PageResult<PmRisk> selectPageByProject(int pageNum, int pageSize, Long projectId, String status, String level);

    /** 导出/列表全列：project_id 等值 + status/level 可选，create_time DESC */
    List<PmRisk> selectListByProject(Long projectId, String status, String level);

    /** 总览高分风险（只取摘要列）：level='red' + status='open'，score DESC + create_time DESC，LIMIT */
    List<PmRisk> selectTopRed(int limit);

    /** 区间新增风险：project_id 等值 + create_time [from, to) */
    List<PmRisk> selectCreatedBetweenByProject(Long projectId, LocalDateTime from, LocalDateTime to);

    /** 未关闭风险数：project_id 等值 + status='open' */
    long countOpenByProject(Long projectId);

    /** 全文检索命中（只取摘要列）：project_id IN + description LIKE，update_time DESC，limit 条且不查 count */
    List<PmRisk> searchTopByProjectIds(Collection<Long> projectIds, String keyword, int limit);

    /** facet 计数：project_id IN + description LIKE */
    long countByProjectIdsLikeDescription(Collection<Long> projectIds, String keyword);

    int insert(PmRisk entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmRisk patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmRisk> selectByProjectId(Long projectId);
}
