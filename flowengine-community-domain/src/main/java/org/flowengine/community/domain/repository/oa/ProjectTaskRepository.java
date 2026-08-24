package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.project.aggregate.ProjectTask;

import java.util.List;
import java.util.Optional;

/**
 * 项目任务仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectTaskRepository {

    Optional<ProjectTask> findById(String id);

    List<ProjectTask> findByProjectId(String projectId);

    List<ProjectTask> findByMilestoneId(String milestoneId);

    List<ProjectTask> findTodoByUserId(String userId, int limit);

    List<ProjectTask> findByKeywordAndFilters(String projectId, String milestoneId, String keyword,
                                              String status, String assigneeId);

    ProjectTask save(ProjectTask task);

    void deleteById(String id);

    int deleteByProjectId(String projectId);

    long countByProjectId(String projectId);

    long countByMilestoneId(String milestoneId);

    long countCompletedByProjectId(String projectId);

    int updateStatus(String id, String status, String updateBy);

    int updateProgress(String id, Integer progress, String updateBy);

    int assignTask(String id, String assigneeId, String assigneeName, String updateBy);
}
