package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Progress;

import java.util.Collection;
import java.util.List;

/**
 * ct_progress 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface ProgressRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(Progress entity);

    Progress findById(Long id);

    List<Progress> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<Progress> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

    List<Progress> findByAuthorAndWorkDate(Long authorId, java.time.LocalDate workDate);

    long countUnreviewed(Long taskId);

}
