package org.flowengine.oaproject.domain.repository.oaproject;

import org.flowengine.domain.Repository;
import org.flowengine.oaproject.domain.model.oaproject.Project;

import java.util.List;

/**
 * 项目仓储接口（领域层仅定义接口，不实现）
 * 实现类位于 flowengine-infrastructure 层
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectRepository extends Repository<Project, Long> {

    /**
     * 根据项目编码查询
     */
    Project findByCode(String projectCode);

    /**
     * 根据部门查询项目列表
     */
    List<Project> findByDeptId(Long deptId);

    /**
     * 根据负责人查询项目列表
     */
    List<Project> findByLeaderUserId(Long leaderUserId);

    /**
     * 查询用户参与的所有项目
     */
    List<Project> findByMemberUserId(Long userId);
}