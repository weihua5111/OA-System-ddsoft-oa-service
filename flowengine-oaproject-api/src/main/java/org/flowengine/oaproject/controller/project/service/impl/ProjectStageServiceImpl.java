package org.flowengine.oaproject.controller.project.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.controller.project.dto.ProjectStageCreateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectStageUpdateDTO;
import org.flowengine.oaproject.controller.project.service.ProjectStageService;
import org.flowengine.oaproject.controller.project.vo.ProjectStageVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 项目阶段服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
public class ProjectStageServiceImpl implements ProjectStageService {

    @Override
    public List<ProjectStageVO> getStageList(Long projectId) {
        log.info("[ProjectStageService] 获取阶段列表, projectId={}", projectId);
        return new ArrayList<>();
    }

    @Override
    public Long createStage(ProjectStageCreateDTO dto, Long userId) {
        log.info("[ProjectStageService] 创建阶段, projectId={}, userId={}", dto.getProjectId(), userId);
        // TODO: 调用Repository保存数据
        return 1L;
    }

    @Override
    public void updateStage(Long id, ProjectStageUpdateDTO dto, Long userId) {
        log.info("[ProjectStageService] 更新阶段, id={}, userId={}", id, userId);
        // TODO: 调用Repository更新数据
    }

    @Override
    public void deleteStage(Long id, Long userId) {
        log.info("[ProjectStageService] 删除阶段, id={}, userId={}", id, userId);
        // TODO: 调用Repository删除数据
    }
}
