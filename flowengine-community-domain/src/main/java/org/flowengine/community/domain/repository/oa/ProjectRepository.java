package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.project.aggregate.ProjectAggregate;

import java.util.List;
import java.util.Optional;

/**
 * 项目仓储接口
 */
public interface ProjectRepository {

    Optional<ProjectAggregate> findById(String id);

    Optional<ProjectAggregate> findByProjectNo(String projectNo);

    List<ProjectAggregate> findByOwnerId(String ownerId);

    List<ProjectAggregate> findByStatus(String status);

    List<ProjectAggregate> findList(String keyword, String status, String leaderId);

    ProjectAggregate save(ProjectAggregate project);

    void deleteById(String id);

    void updateStatus(String id, String status);

    void updateProgress(String id, Integer progress);
}
