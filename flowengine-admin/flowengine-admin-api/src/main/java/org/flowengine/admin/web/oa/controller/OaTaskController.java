package org.flowengine.admin.web.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaTaskAppService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * OA任务管理REST API
 *
 * <p>20261018-chenweihua-安全整改（M-6）：全类补齐权限码。
 * 整改前 16 个端点零权限注解，任何登录用户都能调。当前 Service 仍是
 * {@code log.info} 桩实现（返回空列表 / null / 随机 UUID，不碰数据），
 * 所以补注解不会造成可观测的功能损失；但桩一旦补实，没有权限码就直接等于
 * 一个「登录即可全量增删改工单」的接口 —— 因此在补实之前先把权限立住。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController("feOaTaskController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/task")
@Tag(name = "OA任务管理", description = "任务管理相关接口")
public class OaTaskController {

    private final OaTaskAppService taskAppService;

    @SaCheckPermission("oa:task:query")
    @GetMapping("/list")
    @Operation(summary = "获取任务列表")
    public R<TaskListResp> list(TaskQueryDTO query) {
        log.info("查询任务列表: projectId={}, status={}", query.getProjectId(), query.getStatus());
        TaskListResp resp = taskAppService.listTasks(query);
        return R.ok(resp);
    }

    @SaCheckPermission("oa:task:query")
    @GetMapping("/{id}")
    @Operation(summary = "获取任务详情")
    public R<TaskDetailDTO> getDetail(
            @Parameter(description = "任务ID") @PathVariable String id) {
        log.info("获取任务详情: id={}", id);
        TaskDetailDTO detail = taskAppService.getTaskDetail(id);
        return R.ok(detail);
    }

    @SaCheckPermission("oa:task:add")
    @PostMapping
    @Operation(summary = "创建任务")
    public R<String> create(@Validated @RequestBody TaskCreateDTO dto) {
        log.info("创建任务: title={}", dto.getTitle());
        String id = taskAppService.createTask(dto);
        return R.ok("创建成功", id);
    }

    @SaCheckPermission("oa:task:edit")
    @PutMapping("/{id}")
    @Operation(summary = "更新任务")
    public R<Void> update(
            @Parameter(description = "任务ID") @PathVariable String id,
            @Validated @RequestBody TaskCreateDTO dto) {
        log.info("更新任务: id={}", id);
        taskAppService.updateTask(id, dto);
        return R.ok();
    }

    @SaCheckPermission("oa:task:remove")
    @DeleteMapping("/{id}")
    @Operation(summary = "删除任务")
    public R<Void> delete(
            @Parameter(description = "任务ID") @PathVariable String id) {
        log.info("删除任务: id={}", id);
        taskAppService.deleteTask(id);
        return R.ok();
    }

    @SaCheckPermission("oa:task:edit")
    @PutMapping("/{id}/status")
    @Operation(summary = "更新任务状态")
    public R<Void> updateStatus(
            @Parameter(description = "任务ID") @PathVariable String id,
            @Parameter(description = "状态") @RequestParam String status) {
        log.info("更新任务状态: id={}, status={}", id, status);
        taskAppService.updateTaskStatus(id, status);
        return R.ok();
    }

    @SaCheckPermission("oa:task:edit")
    @PostMapping("/{id}/finish")
    @Operation(summary = "完成任务")
    public R<Void> finish(
            @Parameter(description = "任务ID") @PathVariable String id) {
        log.info("完成任务: id={}", id);
        taskAppService.finishTask(id);
        return R.ok();
    }

    @SaCheckPermission("oa:task:query")
    @GetMapping("/count")
    @Operation(summary = "获取任务统计")
    public R<TaskCountDTO> getCount(
            @Parameter(description = "搜索类型") @RequestParam(required = false) String searchType) {
        log.info("获取任务统计: searchType={}", searchType);
        TaskCountDTO count = taskAppService.getTaskCount(searchType);
        return R.ok(count);
    }

    @SaCheckPermission("oa:task:query")
    @GetMapping("/statistics")
    @Operation(summary = "获取任务统计数据")
    public R<TaskStatisticsDTO> getStatistics(
            @Parameter(description = "项目ID") @RequestParam(required = false) String projectId) {
        log.info("获取任务统计数据: projectId={}", projectId);
        TaskStatisticsDTO statistics = taskAppService.getTaskStatistics(projectId);
        return R.ok(statistics);
    }

    @SaCheckPermission("oa:task:query")
    @GetMapping("/month")
    @Operation(summary = "获取任务月历数据")
    public R<List<TaskMonthDTO>> getMonthData(
            @Parameter(description = "日期") @RequestParam String date) {
        log.info("获取任务月历数据: date={}", date);
        List<TaskMonthDTO> monthData = taskAppService.getMonthData(date);
        return R.ok(monthData);
    }

    @SaCheckPermission("oa:task:query")
    @PostMapping("/listNum")
    @Operation(summary = "获取日历面板日期单元格数据")
    public R<Map<String, Integer>> getListNum(@RequestBody TaskListNumDTO dto) {
        log.info("获取日历面板日期单元格数据: year={}, month={}", dto.getYear(), dto.getMonth());
        Map<String, Integer> data = taskAppService.getListNum(dto);
        return R.ok(data);
    }

    @SaCheckPermission("oa:task:query")
    @GetMapping("/view/tree")
    @Operation(summary = "获取甘特图树形数据")
    public R<List<GanttTaskDTO>> getGanttTreeData(
            @Parameter(description = "项目ID") @RequestParam(required = false) String projectId) {
        log.info("获取甘特图树形数据: projectId={}", projectId);
        List<GanttTaskDTO> treeData = taskAppService.getGanttTreeData(projectId);
        return R.ok(treeData);
    }

    @SaCheckPermission("oa:task:query")
    @GetMapping("/stages")
    @Operation(summary = "获取项目阶段列表")
    public R<List<ProjectStageDTO>> getStages(
            @Parameter(description = "项目ID") @RequestParam String projectId) {
        log.info("获取项目阶段列表: projectId={}", projectId);
        List<ProjectStageDTO> stages = taskAppService.getStages(projectId);
        return R.ok(stages);
    }

    @SaCheckPermission("oa:task:add")
    @PostMapping("/stages")
    @Operation(summary = "创建项目阶段")
    public R<String> createStage(@Validated @RequestBody ProjectStageCreateDTO dto) {
        log.info("创建项目阶段: projectId={}, name={}", dto.getProjectId(), dto.getName());
        String id = taskAppService.createStage(dto);
        return R.ok("创建成功", id);
    }

    @SaCheckPermission("oa:task:edit")
    @PutMapping("/stages/{id}")
    @Operation(summary = "更新项目阶段")
    public R<Void> updateStage(
            @Parameter(description = "阶段ID") @PathVariable String id,
            @Validated @RequestBody ProjectStageCreateDTO dto) {
        log.info("更新项目阶段: id={}", id);
        taskAppService.updateStage(id, dto);
        return R.ok();
    }

    @SaCheckPermission("oa:task:remove")
    @DeleteMapping("/stages/{id}")
    @Operation(summary = "删除项目阶段")
    public R<Void> deleteStage(
            @Parameter(description = "阶段ID") @PathVariable String id) {
        log.info("删除项目阶段: id={}", id);
        taskAppService.deleteStage(id);
        return R.ok();
    }
}
