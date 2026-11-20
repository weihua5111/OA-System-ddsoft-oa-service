package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Worklog;

import java.util.Collection;
import java.util.List;

/**
 * ct_worklog 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface WorklogRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(Worklog entity);

    Worklog findById(Long id);

    List<Worklog> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<Worklog> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

    java.math.BigDecimal sumApprovedHours(Long taskId);

    List<Worklog> findByUserAndWorkDateBetween(Long userId, java.time.LocalDate from, java.time.LocalDate to);

    /** 某日全部工时（日报预填用，上限 200） */
    List<Worklog> findByWorkDate(java.time.LocalDate workDate);

}
