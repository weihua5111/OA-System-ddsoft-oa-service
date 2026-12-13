package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmIssue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** pm_issue 仓储端口（M4 pm P3 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmIssueRepository {

    PmIssue selectById(Long id);

    List<PmIssue> selectByIds(List<Long> ids);

    /** 项目缺陷分页：列表排除 description 大字段，status/priority 可选，create_time DESC */
    PageResult<PmIssue> selectPageByProject(int pageNum, int pageSize, Long projectId, String status, String priority);

    /** 区间新增缺陷：project_id 等值 + create_time [from, to) */
    List<PmIssue> selectCreatedBetweenByProject(Long projectId, LocalDateTime from, LocalDateTime to);

    /** 升级扫描：status IN(open,in_progress) + target_date 非空且早于 today */
    List<PmIssue> selectOverdueUnfinished(LocalDate today);

    /** 全文检索命中（只取摘要列）：project_id IN + (title LIKE OR description LIKE)，update_time DESC，limit 条且不查 count */
    List<PmIssue> searchTopByKeywords(Collection<Long> projectIds, String keyword, int limit);

    /** facet 计数：project_id IN + (title LIKE OR description LIKE) */
    long countByKeywords(Collection<Long> projectIds, String keyword);

    int insert(PmIssue entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmIssue patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmIssue> selectByProjectId(Long projectId);
}
