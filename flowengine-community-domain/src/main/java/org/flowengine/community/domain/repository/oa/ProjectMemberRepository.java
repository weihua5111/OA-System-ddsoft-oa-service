package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.project.aggregate.ProjectMember;

import java.util.List;
import java.util.Optional;

/**
 * 项目成员仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectMemberRepository {

    Optional<ProjectMember> findById(String id);

    List<ProjectMember> findByProjectId(String projectId);

    List<ProjectMember> findByUserId(String userId);

    Optional<ProjectMember> findByProjectAndUser(String projectId, String userId);

    ProjectMember save(ProjectMember member);

    void deleteById(String id);

    int deleteByProjectId(String projectId);

    long countByProjectId(String projectId);

    long countByUserId(String userId);

    long countByProjectIdAndUserId(String projectId, String userId);

    int batchInsert(List<ProjectMember> members);
}
