package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * OA甘特图应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaGanttAppService {

    public List<GanttTaskDTO> getGanttData(String projectId) {
        log.info("获取甘特图数据: projectId={}", projectId);
        return new ArrayList<>();
    }

    public GanttConfigDTO getConfig(String projectId) {
        log.info("获取甘特图配置: projectId={}", projectId);
        GanttConfigDTO config = new GanttConfigDTO();
        config.setProjectId(projectId);
        config.setViewMode("day");
        config.setShowFinishDate(true);
        config.setShowManager(true);
        config.setShowProgress(true);
        return config;
    }

    public void updateTaskDates(GanttTaskUpdateDTO dto) {
        log.info("更新甘特图任务日期: taskId={}", dto.getId());
    }

    public void updateTaskProgress(String taskId, Integer progress) {
        log.info("更新甘特图任务进度: taskId={}, progress={}", taskId, progress);
    }
}
