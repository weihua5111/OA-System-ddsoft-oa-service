package org.flowengine.oaproject.application.project;

import org.flowengine.oaproject.controller.project.dto.ProjectCreateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectQueryDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectUpdateDTO;
import org.flowengine.oaproject.vo.project.ProjectDetailVO;
import org.flowengine.oaproject.vo.project.ProjectListVO;
import org.flowengine.oaproject.vo.project.ProjectStatVO;

import java.util.List;
import java.util.Map;

public interface ProjectApplication {

    ProjectDetailVO createProject(ProjectCreateDTO dto, Long userId);

    ProjectDetailVO updateProject(Long projectId, ProjectUpdateDTO dto, Long userId);

    void deleteProject(Long projectId, Long userId);

    void lockProject(Long projectId, Long userId);

    void unlockProject(Long projectId, Long userId);

    void moveProject(Long projectId, Long newParentId, Long userId);

    Map<String, Object> queryProjectList(ProjectQueryDTO query);

    ProjectDetailVO getProjectDetail(Long id);

    ProjectStatVO getProjectStats();

    List<ProjectListVO> getTopLevelProjects();

    List<ProjectListVO> getSubProjects(Long parentId);

    List<ProjectListVO> getProjectTree(Long projectId);

    String getProjectBreadcrumb(Long projectId);
}
