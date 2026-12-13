package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmWorklog;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** pm_worklog 仓储端口（M4 pm P3 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmWorklogRepository {

    PmWorklog selectById(Long id);

    List<PmWorklog> selectByIds(List<Long> ids);

    /** 工时分页：projectId/taskId/userId/status/dateFrom/dateTo 全部可选，work_date DESC + create_time DESC */
    PageResult<PmWorklog> selectPageByFilter(int pageNum, int pageSize, Long projectId, Long taskId, Long userId,
                                             String status, LocalDate dateFrom, LocalDate dateTo);

    /** 导出口径列表：与 selectPageByFilter 同谓词同排序，不分页 */
    List<PmWorklog> selectListByFilter(Long projectId, Long taskId, Long userId,
                                       String status, LocalDate dateFrom, LocalDate dateTo);

    /** 待审批工时置顶列表：status='submitted' + create_time DESC + LIMIT；projectIds=null 不限范围（超管） */
    List<PmWorklog> selectSubmittedTop(int limit, Collection<Long> projectIds);

    /** 当日合计取数（只取 hours 列）：user_id + work_date 等值 + status IN + excludeId 可选排除自身 */
    List<PmWorklog> selectDayCountHours(Long userId, LocalDate workDate, Collection<String> dayCountStatuses,
                                        Long excludeId);

    /** 已审批工时取数（只取 hours 列）：project_id 等值 + status='approved' + work_date [from,to] */
    List<PmWorklog> selectApprovedHours(Long projectId, LocalDate from, LocalDate to);

    /** 统计取数（只取 user_id/user_name/work_type/hours 列）：project_id 等值 + status='approved' + work_date 区间可选 */
    List<PmWorklog> selectStatsRows(Long projectId, LocalDate dateFrom, LocalDate dateTo);

    /** 任务子树工时：task_id IN */
    List<PmWorklog> selectByTaskIds(Collection<Long> taskIds);

    /** 红冲单计数：red_flush_of 等值 + status != rejectedStatus */
    long countRedFlushOf(Long worklogId, String rejectedStatus);

    int insert(PmWorklog entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmWorklog patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmWorklog> selectByProjectId(Long projectId);
}
