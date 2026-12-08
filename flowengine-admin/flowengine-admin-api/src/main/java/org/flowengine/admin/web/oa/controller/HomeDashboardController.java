package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 首页仪表盘REST API
 * 暴露前端期望的路径: /dashboard, /task, /backlog, /quick-app
 *
 */
@Slf4j
@RestController("feHomeDashboardController")
@RequiredArgsConstructor
@RequestMapping
@Tag(name = "首页仪表盘", description = "首页仪表盘数据接口")
@SaCheckLogin
public class HomeDashboardController {

    private final OaDashboardAppService dashboardAppService;

    @GetMapping("/dashboard/data")
    @Operation(summary = "获取仪表盘数据", description = "获取首页仪表盘统计数据")
    public R<DashboardDataDTO> getDashboardData(
            @Parameter(description = "项目标识") @RequestParam(required = false, defaultValue = "srjeeping") String project) {
        log.info("获取仪表盘数据: project={}", project);
        DashboardDataDTO data = dashboardAppService.getDashboardData(project);
        return R.ok(data);
    }

    @GetMapping("/task/list")
    @Operation(summary = "获取前端任务列表", description = "获取前端首页任务列表")
    public R<List<TaskItemVO>> getTaskList() {
        log.info("获取前端任务列表");
        List<TaskItemVO> list = dashboardAppService.getTaskList();
        return R.ok(list);
    }

    @GetMapping("/task/statistics")
    @Operation(summary = "获取前端任务统计", description = "获取前端首页任务统计数据")
    public R<TaskStatisticsVO> getTaskStatistics() {
        log.info("获取前端任务统计");
        TaskStatisticsVO statistics = dashboardAppService.getTaskStatistics();
        return R.ok(statistics);
    }

    @GetMapping("/backlog/list")
    @Operation(summary = "获取前端待办列表", description = "获取前端首页待办列表")
    public R<List<BacklogItemVO>> getBacklogList() {
        log.info("获取前端待办列表");
        List<BacklogItemVO> list = dashboardAppService.getBacklogList();
        return R.ok(list);
    }

    @GetMapping("/backlog/statistics")
    @Operation(summary = "获取前端待办统计", description = "获取前端首页待办统计数据")
    public R<BacklogStatisticsVO> getBacklogStatistics() {
        log.info("获取前端待办统计");
        BacklogStatisticsVO statistics = dashboardAppService.getBacklogStatistics();
        return R.ok(statistics);
    }

    @GetMapping("/quick-app/list")
    @Operation(summary = "获取快捷应用列表", description = "获取首页快捷应用列表")
    public R<List<QuickAppDTO>> getQuickAppList() {
        log.info("获取快捷应用列表");
        List<QuickAppDTO> list = dashboardAppService.getQuickAppList();
        return R.ok(list);
    }

    @PostMapping("/quick-app/add")
    @Operation(summary = "添加快捷应用", description = "在首页添加快捷应用")
    public R<String> addQuickApp(@RequestBody QuickAppDTO dto) {
        log.info("添加快捷应用: name={}", dto.getName());
        String id = dashboardAppService.addQuickApp(dto);
        return R.ok("添加成功", id);
    }

    @DeleteMapping("/quick-app/{id}")
    @Operation(summary = "移除快捷应用", description = "从首页移除快捷应用")
    public R<Void> removeQuickApp(
            @Parameter(description = "应用ID") @PathVariable String id) {
        log.info("移除快捷应用: id={}", id);
        dashboardAppService.removeQuickApp(id);
        return R.ok("success");
    }
}
