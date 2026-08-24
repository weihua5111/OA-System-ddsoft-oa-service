package org.flowengine.oaproject.controller.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.oaproject.controller.project.dto.ProjectCreateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectQueryDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectUpdateDTO;
import org.flowengine.oaproject.controller.project.vo.ProjectStatsVO;
import org.flowengine.oaproject.controller.project.vo.ProjectVO;

import java.util.List;

public interface ProjectService {

    Page<ProjectVO> queryProjectPage(ProjectQueryDTO query, int pageNo, int pageSize);

    ProjectVO getProjectDetail(Long id);

    ProjectVO createProject(ProjectCreateDTO dto, Long userId);

    ProjectVO updateProject(ProjectUpdateDTO dto, Long userId);

    void deleteProject(Long id, Long userId);

    void lockProject(Long id, Long userId);

    void unlockProject(Long id, Long userId);

    ProjectStatsVO getProjectStats();

    List<ProjectVO> getSubProjectList(Long parentId);

    List<ProjectVO> getTopLevelProjectList();

    List<ProjectVO> getAncestorProjectList(Long projectId);

    List<ProjectVO> getProjectTree(Long projectId);

    Long createSubProject(ProjectCreateDTO dto, Long parentId, Long userId);

    void moveProject(Long projectId, Long newParentId, Long userId);

    String getProjectBreadcrumb(Long projectId);

    List<ProjectVO> getProjectsByDateRange(String startDate, String endDate);
}
