package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaGanttAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * OA甘特图REST API
 *
 */
@Slf4j
@RestController("feOaGanttController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/gantt")
@Tag(name = "OA甘特图", description = "甘特图相关接口")
@SaCheckLogin
public class OaGanttController {

    private final OaGanttAppService ganttAppService;

    @GetMapping("/data")
    @Operation(summary = "获取甘特图数据")
    public R<List<GanttTaskDTO>> getData(
            @Parameter(description = "项目ID") @RequestParam(required = false) String projectId) {
        log.info("获取甘特图数据: projectId={}", projectId);
        List<GanttTaskDTO> data = ganttAppService.getGanttData(projectId);
        return R.ok(data);
    }

    @GetMapping("/config")
    @Operation(summary = "获取甘特图配置")
    public R<GanttConfigDTO> getConfig(
            @Parameter(description = "项目ID") @RequestParam(required = false) String projectId) {
        log.info("获取甘特图配置: projectId={}", projectId);
        GanttConfigDTO config = ganttAppService.getConfig(projectId);
        return R.ok(config);
    }

    @PutMapping("/task/dates")
    @Operation(summary = "更新甘特图任务日期")
    public R<Void> updateTaskDates(@Validated @RequestBody GanttTaskUpdateDTO dto) {
        log.info("更新甘特图任务日期: taskId={}", dto.getId());
        ganttAppService.updateTaskDates(dto);
        return R.ok("success");
    }

    @PutMapping("/task/progress")
    @Operation(summary = "更新甘特图任务进度")
    public R<Void> updateTaskProgress(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "进度") @RequestParam Integer progress) {
        log.info("更新甘特图任务进度: taskId={}, progress={}", taskId, progress);
        ganttAppService.updateTaskProgress(taskId, progress);
        return R.ok("success");
    }
}
