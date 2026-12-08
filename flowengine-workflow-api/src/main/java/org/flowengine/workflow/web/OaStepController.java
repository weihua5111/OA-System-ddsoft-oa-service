package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.OaStepApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * OA步骤控制器
 * 提供OA表单步骤的配置管理接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/oa/step")
@Tag(name = "OA步骤管理", description = "OA表单步骤的配置管理")
@SaCheckLogin
public class OaStepController {

    private final OaStepApplicationService oaStepApplicationService;

    /**
     * 获取OA步骤列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取OA步骤列表", description = "获取指定流程的OA步骤配置列表")
    public R<List<Map<String, Object>>> getOaSteps(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取OA步骤列表: procId={}", procId);
        List<Map<String, Object>> steps = oaStepApplicationService.getOaSteps(procId);
        return R.ok(steps);
    }

    /**
     * 保存OA步骤
     */
    @PostMapping("/save")
    @Operation(summary = "保存OA步骤", description = "保存或更新OA步骤配置")
    public R<Void> saveOaStep(
            @RequestBody Map<String, Object> params) {
        log.info("保存OA步骤: procId={}", params.get("procId"));
        oaStepApplicationService.saveOaStep(params);
        return R.ok("success");
    }

    /**
     * 批量保存OA步骤
     */
    @PostMapping("/saveBatch")
    @Operation(summary = "批量保存OA步骤", description = "批量保存OA步骤配置")
    public R<Void> saveOaSteps(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @RequestBody List<Map<String, Object>> steps) {
        log.info("批量保存OA步骤: procId={}, count={}", procId, steps.size());
        oaStepApplicationService.saveOaSteps(procId, steps);
        return R.ok("success");
    }

    /**
     * 获取OA视图步骤列表
     */
    @GetMapping("/vstep/list")
    @Operation(summary = "获取OA视图步骤列表", description = "获取指定流程的OA视图步骤配置列表")
    public R<List<Map<String, Object>>> getOaVSteps(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取OA视图步骤列表: procId={}", procId);
        List<Map<String, Object>> vSteps = oaStepApplicationService.getOaVSteps(procId);
        return R.ok(vSteps);
    }

    /**
     * 保存OA视图步骤
     */
    @PostMapping("/vstep/save")
    @Operation(summary = "保存OA视图步骤", description = "保存或更新OA视图步骤配置")
    public R<Void> saveOaVStep(
            @RequestBody Map<String, Object> params) {
        log.info("保存OA视图步骤: procId={}, vStepId={}", params.get("procId"), params.get("vStepId"));
        oaStepApplicationService.saveOaVStep(params);
        return R.ok("success");
    }

    /**
     * 删除OA视图步骤
     */
    @PostMapping("/vstep/delete")
    @Operation(summary = "删除OA视图步骤", description = "删除指定的OA视图步骤")
    public R<Void> deleteOaVStep(
            @Parameter(description = "视图步骤ID") @RequestParam String vStepId) {
        log.info("删除OA视图步骤: vStepId={}", vStepId);
        oaStepApplicationService.deleteOavStep(vStepId);
        return R.ok("success");
    }

    /**
     * 获取OA步骤详情
     */
    @GetMapping("/detail")
    @Operation(summary = "获取OA步骤详情", description = "获取OA步骤的详细信息")
    public R<Map<String, Object>> getOaStepDetail(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        log.info("获取OA步骤详情: procId={}, stepId={}", procId, stepId);
        Map<String, Object> detail = oaStepApplicationService.getOaStepDetail(procId, stepId);
        return R.ok(detail);
    }
}
