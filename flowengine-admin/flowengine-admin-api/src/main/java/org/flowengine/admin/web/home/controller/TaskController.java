package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.TaskCreateRequest;
import org.flowengine.admin.application.home.dto.TaskDTO;
import org.flowengine.admin.application.home.dto.TaskDetailDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务REST API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/task")
@Tag(name = "任务管理", description = "任务相关接口")
public class TaskController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取任务列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取任务列表", description = "获取当前用户的任务列表")
    public R<List<TaskDTO>> getTaskList() {
        log.info("获取任务列表");
        List<TaskDTO> tasks = homeDashboardAppService.getTaskList();
        return R.ok(tasks);
    }

    /**
     * 获取任务详情
     */
    @GetMapping("/detail/{id}")
    @Operation(summary = "获取任务详情", description = "根据ID获取任务详情")
    public R<TaskDetailDTO> getTaskDetail(
            @Parameter(description = "任务ID") @PathVariable String id) {
        log.info("获取任务详情: taskId={}", id);
        TaskDetailDTO detail = homeDashboardAppService.getTaskDetail(id);
        return R.ok(detail);
    }

    /**
     * 创建任务
     */
    @PostMapping
    @Operation(summary = "创建任务", description = "创建新任务")
    public R<String> createTask(@RequestBody @Valid TaskCreateRequest request) {
        log.info("创建任务: title={}", request.getTitle());
        String taskId = homeDashboardAppService.createTask(request);
        return R.ok("创建成功", taskId);
    }
}
