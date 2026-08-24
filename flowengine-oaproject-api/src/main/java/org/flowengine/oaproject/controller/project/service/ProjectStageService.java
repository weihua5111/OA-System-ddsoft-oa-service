package org.flowengine.oaproject.controller.project.service;

import org.flowengine.oaproject.controller.project.dto.ProjectStageCreateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectStageUpdateDTO;
import org.flowengine.oaproject.controller.project.vo.ProjectStageVO;

import java.util.List;

public interface ProjectStageService {

    List<ProjectStageVO> getStageList(Long projectId);

    Long createStage(ProjectStageCreateDTO dto, Long userId);

    void updateStage(Long id, ProjectStageUpdateDTO dto, Long userId);

    void deleteStage(Long id, Long userId);
}
