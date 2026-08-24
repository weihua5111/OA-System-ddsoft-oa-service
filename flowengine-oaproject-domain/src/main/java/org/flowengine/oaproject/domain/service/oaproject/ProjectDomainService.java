package org.flowengine.oaproject.domain.service.oaproject;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.domain.model.oaproject.Project;
import org.flowengine.oaproject.domain.model.oaproject.ProjectStage;
import org.flowengine.oaproject.domain.repository.oaproject.ProjectRepository;
import org.flowengine.oaproject.domain.repository.oaproject.ProjectStageRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目领域服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RequiredArgsConstructor
public class ProjectDomainService {

    private final ProjectRepository projectRepository;
    private final ProjectStageRepository stageRepository;

    /**
     * 创建项目并初始化默认阶段
     */
    public Project createProjectWithStages(Project project, int stageCount) {
        Project existing = projectRepository.findByCode(project.getProjectCode());
        if (existing != null) {
            throw new IllegalArgumentException("项目编码已存在: " + project.getProjectCode());
        }

        Project savedProject = projectRepository.save(project);
        log.info("项目创建成功: id={}, name={}", savedProject.getId(), savedProject.getProjectName());

        for (int i = 1; i <= stageCount; i++) {
            ProjectStage stage = new ProjectStage();
            stage.setProjectId(savedProject.getId());
            stage.setStageName("阶段 " + i);
            stage.setStageOrder(i);
            stage.setStatus(0);
            stageRepository.save(stage);
        }

        return savedProject;
    }

    /**
     * 启动项目（包含状态机验证）
     */
    public void startProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new IllegalArgumentException("项目不存在: " + projectId));

        project.start();
        projectRepository.save(project);
        log.info("项目已启动: id={}", projectId);
    }

    /**
     * 完成项目（验证所有阶段已完成）
     */
    public void finishProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new IllegalArgumentException("项目不存在: " + projectId));

        List<ProjectStage> stages = stageRepository.findByProjectIdOrderByStageOrderAsc(projectId);
        boolean allCompleted = stages.stream().allMatch(s -> Integer.valueOf(2).equals(s.getStatus()));
        if (!allCompleted && !stages.isEmpty()) {
            throw new IllegalStateException("存在未完成的阶段，项目无法结束");
        }

        project.finish();
        projectRepository.save(project);
        log.info("项目已完成: id={}", projectId);
    }

    /**
     * 估算项目剩余时间
     */
    public long calculateRemainingDays(Long projectId) {
        Project project = projectRepository.findById(projectId).orElse(null);
        if (project == null || project.getEndDate() == null) {
            return -1;
        }

        LocalDateTime baseStart = project.getStartDate() != null ? project.getStartDate() : LocalDateTime.now();
        long total = Duration.between(baseStart, project.getEndDate()).toDays();
        long elapsed = Duration.between(baseStart, LocalDateTime.now()).toDays();
        return Math.max(0, total - elapsed);
    }
}
