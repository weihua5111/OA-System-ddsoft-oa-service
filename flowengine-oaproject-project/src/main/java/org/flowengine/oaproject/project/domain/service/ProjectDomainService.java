package org.flowengine.oaproject.project.domain.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.project.domain.model.Project;
import org.flowengine.oaproject.project.domain.repository.ProjectRepository;
import org.springframework.stereotype.Component;

/**
 * 项目领域服务（DDD核心）
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@RequiredArgsConstructor
public class ProjectDomainService {

    private final ProjectRepository projectRepository;

    /**
     * 创建项目
     */
    public void createProject(Project project) {
        if (!project.canEdit()) {
            throw new IllegalStateException("项目状态不允许创建");
        }
        projectRepository.save(project);
    }

    /**
     * 完成项目
     */
    public void completeProject(Long projectId) {
        Project project = projectRepository.findById(projectId);
        if (project == null) {
            throw new IllegalStateException("项目不存在");
        }
        project.complete();
        projectRepository.update(project);
    }

    /**
     * 更新项目进度
     */
    public void updateProgress(Long projectId, int progress) {
        Project project = projectRepository.findById(projectId);
        if (project == null) {
            throw new IllegalStateException("项目不存在");
        }
        project.updateProgress(progress);
        projectRepository.update(project);
    }
}
