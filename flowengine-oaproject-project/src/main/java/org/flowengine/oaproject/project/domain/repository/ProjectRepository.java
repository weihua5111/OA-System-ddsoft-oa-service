package org.flowengine.oaproject.project.domain.repository;

import org.flowengine.oaproject.project.domain.model.Project;
import org.flowengine.oaproject.project.domain.model.ProjectStats;

import java.util.List;

/**
 * 项目仓储接口（DDD核心）
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
public interface ProjectRepository {

    /**
     * 保存项目聚合根
     */
    void save(Project project);

    /**
     * 更新项目聚合根
     */
    void update(Project project);

    /**
     * 根据ID查询项目
     */
    Project findById(Long id);

    /**
     * 查询项目列表
     */
    List<Project> findAll();

    /**
     * 获取项目统计
     */
    ProjectStats getStats();

    /**
     * 删除项目
     */
    void delete(Long id);
}
