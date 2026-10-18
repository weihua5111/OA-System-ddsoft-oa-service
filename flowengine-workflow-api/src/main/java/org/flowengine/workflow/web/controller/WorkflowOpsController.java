package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.HighPerformanceOpsService;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/ops")
@Tag(name = "高性能运维", description = "高性能运维管理接口 - 支持3000+TPS")
public class WorkflowOpsController {

    private final HighPerformanceOpsService opsService;

    @GetMapping("/log/levels")
    @Operation(summary = "获取日志级别", description = "获取当前所有Logger的日志级别")
    public R<Map<String, String>> getLogLevels() {
        return R.ok(opsService.getLogLevels());
    }

    @PutMapping("/log/level")
    @Operation(summary = "设置日志级别", description = "动态设置指定Logger的日志级别")
    public R<String> setLogLevel(
            @Parameter(description = "Logger名称") @RequestParam String loggerName,
            @Parameter(description = "日志级别") @RequestParam String level) {
        // 20261017-R2B(R2-050)：动态改日志级别属运维动作，system:ops:manage 未注册，内联管理员守卫
        assertOpsAdmin();
        log.info("设置日志级别: logger={}, level={}", loggerName, level);
        opsService.setLogLevel(loggerName, level);
        return new R<>(R.SUCCESS_CODE, "设置成功", "设置成功");
    }

    @DeleteMapping("/log/level")
    @Operation(summary = "重置日志级别", description = "重置指定Logger的日志级别")
    public R<String> resetLogLevel(
            @Parameter(description = "Logger名称") @RequestParam String loggerName) {
        // 20261017-R2B(R2-050)：重置日志级别属运维动作，内联管理员守卫
        assertOpsAdmin();
        log.info("重置日志级别: logger={}", loggerName);
        opsService.resetLogLevel(loggerName);
        return new R<>(R.SUCCESS_CODE, "重置成功", "重置成功");
    }

    @GetMapping("/log/history")
    @Operation(summary = "获取日志级别历史", description = "获取日志级别变更历史记录")
    public R<List<Map<String, Object>>> getLogLevelHistory() {
        return R.ok(opsService.getLogLevelHistory());
    }

    @GetMapping("/optimization/flags")
    @Operation(summary = "获取优化开关", description = "获取当前性能优化开关状态")
    public R<Map<String, Boolean>> getOptimizationFlags() {
        log.debug("获取优化开关配置");
        return R.ok(opsService.getOptimizationFlags());
    }

    @PutMapping("/optimization/flag")
    @Operation(summary = "设置优化开关", description = "设置指定优化开关的状态")
    public R<String> setOptimizationFlag(
            @Parameter(description = "开关名称") @RequestParam String flagName,
            @Parameter(description = "是否启用") @RequestParam boolean enabled) {
        // 20261017-R2B(R2-050)：开关性能优化属运维动作，内联管理员守卫
        assertOpsAdmin();
        log.info("设置优化开关: flag={}, enabled={}", flagName, enabled);
        opsService.setOptimizationFlag(flagName, enabled);
        return new R<>(R.SUCCESS_CODE, "设置成功", "设置成功");
    }

    @GetMapping("/optimization/flag")
    @Operation(summary = "获取优化开关", description = "获取指定优化开关的状态")
    public R<Boolean> getOptimizationFlag(
            @Parameter(description = "开关名称") @RequestParam String flagName) {
        return R.ok(opsService.getOptimizationFlag(flagName));
    }

    @PostMapping("/optimization/profile")
    @Operation(summary = "应用优化配置", description = "应用预设的性能优化配置")
    public R<String> applyOptimizationProfile(
            @Parameter(description = "配置名称") @RequestParam String profile) {
        // 20261017-R2B(R2-050)：应用优化配置属运维动作，内联管理员守卫
        assertOpsAdmin();
        log.info("应用优化配置: profile={}", profile);
        opsService.applyOptimizationProfile(profile);
        return new R<>(R.SUCCESS_CODE, "应用成功", "应用成功");
    }

    @GetMapping("/rebuild/status")
    @Operation(summary = "获取重建任务状态", description = "获取历史数据重建任务的状态")
    public R<Map<String, Object>> getRebuildTaskStatus(
            @Parameter(description = "任务ID") @RequestParam String taskId) {
        log.debug("获取重建任务状态: taskId={}", taskId);
        return R.ok(opsService.getRebuildTaskStatus(taskId));
    }

    @PostMapping("/rebuild/task")
    @Operation(summary = "创建重建任务", description = "创建历史数据重建任务")
    public R<String> createRebuildTask(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "开始时间") @RequestParam String startTime,
            @Parameter(description = "结束时间") @RequestParam String endTime) {
        // 20261017-R2B(R2-050)：发起历史数据重建属运维动作，内联管理员守卫
        assertOpsAdmin();
        String taskId = opsService.createRebuildTask(procId,
                java.time.LocalDateTime.parse(startTime),
                java.time.LocalDateTime.parse(endTime));
        return new R<>(R.SUCCESS_CODE, "success", taskId);
    }

    @DeleteMapping("/rebuild/task")
    @Operation(summary = "取消重建任务", description = "取消指定的历史数据重建任务")
    public R<String> cancelRebuildTask(
            @Parameter(description = "任务ID") @RequestParam String taskId) {
        // 20261017-R2B(R2-050)：取消重建任务属运维动作，内联管理员守卫
        assertOpsAdmin();
        log.info("取消重建任务: taskId={}", taskId);
        opsService.cancelRebuildTask(taskId);
        return new R<>(R.SUCCESS_CODE, "取消成功", "取消成功");
    }

    @GetMapping("/rebuild/tasks")
    @Operation(summary = "获取重建任务列表", description = "获取所有历史数据重建任务")
    public R<List<Map<String, Object>>> getRebuildTasks() {
        return R.ok(opsService.getRebuildTasks());
    }

    @GetMapping("/model/debug")
    @Operation(summary = "获取模型调试信息", description = "获取指定模型的调试信息")
    public R<Map<String, Object>> getModelDebugInfo(
            @Parameter(description = "模型ID") @RequestParam String modelId) {
        return R.ok(opsService.getModelDebugInfo(modelId));
    }

    @PostMapping("/model/test-deploy")
    @Operation(summary = "测试模型部署", description = "测试模型的部署")
    public R<Map<String, Object>> testModelDeploy(
            @Parameter(description = "模型ID") @RequestParam String modelId) {
        // 20261017-R2B(R2-050)：测试部署属运维动作，内联管理员守卫
        assertOpsAdmin();
        return R.ok(opsService.testModelDeploy(modelId));
    }

    @PostMapping("/model/validate")
    @Operation(summary = "验证模型", description = "验证模型定义的正确性")
    public R<Map<String, Object>> validateModel(
            @Parameter(description = "模型JSON") @RequestParam String modelJson) {
        return R.ok(opsService.validateModel(modelJson));
    }

    /**
     * 20261017-R2B(R2-050)：运维写操作（日志级别/优化开关/数据重建/测试部署），
     * system:ops:manage 未注册，内联管理员守卫。
     */
    private void assertOpsAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限执行运维操作，请联系管理员");
        }
    }
}
