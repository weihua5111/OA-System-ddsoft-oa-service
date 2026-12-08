package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.OaStepApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkNameApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程模型步骤配置前端适配控制器
 * 提供模型步骤配置的接口，与前端URL保持一致
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/model")
@Tag(name = "流程模型步骤配置(前端适配)", description = "URL与前端保持一致")
@SaCheckLogin
public class ModelStepConfigController {

    private final OaStepApplicationService oaStepApplicationService;
    private final WorkNameApplicationService workNameApplicationService;

    // ========== OA步骤配置 ==========

    /**
     * 保存OA步骤
     * 前端调用: POST /model/saveoastep
     */
    @PostMapping("/saveoastep")
    @Operation(summary = "保存OA步骤", description = "保存或更新OA步骤配置")
    public R<Void> saveOaStep(@RequestBody Map<String, Object> params) {
        log.info("保存OA步骤: {}", params);
        oaStepApplicationService.saveOaStep(params);
        return R.ok("success");
    }

    /**
     * 批量保存OA步骤
     * 前端调用: POST /model/saveoasteps
     */
    @PostMapping("/saveoasteps")
    @Operation(summary = "批量保存OA步骤", description = "批量保存OA步骤配置")
    public R<Void> saveOaSteps(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @RequestBody List<Map<String, Object>> steps) {
        log.info("批量保存OA步骤: procId={}, count={}", procId, steps.size());
        oaStepApplicationService.saveOaSteps(procId, steps);
        return R.ok("success");
    }

    /**
     * 获取OA步骤列表
     * 前端调用: GET /model/getoasteps
     */
    @GetMapping("/getoasteps")
    @Operation(summary = "获取OA步骤列表", description = "获取指定流程的OA步骤配置列表")
    public R<List<Map<String, Object>>> getOaSteps(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取OA步骤列表: procId={}", procId);
        List<Map<String, Object>> steps = oaStepApplicationService.getOaSteps(procId);
        return R.ok(steps);
    }

    /**
     * 获取OA步骤详情
     * 前端调用: GET /model/getoastep
     */
    @GetMapping("/getoastep")
    @Operation(summary = "获取OA步骤详情", description = "获取OA步骤的详细信息")
    public R<Map<String, Object>> getOaStepDetail(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        log.info("获取OA步骤详情: procId={}, stepId={}", procId, stepId);
        Map<String, Object> detail = oaStepApplicationService.getOaStepDetail(procId, stepId);
        return R.ok(detail);
    }

    // ========== OA虚拟步骤配置 ==========

    /**
     * 保存OA虚拟步骤
     * 前端调用: POST /model/saveoavstep
     */
    @PostMapping("/saveoavstep")
    @Operation(summary = "保存OA虚拟步骤", description = "保存或更新OA虚拟步骤配置")
    public R<Void> saveOaVStep(@RequestBody Map<String, Object> params) {
        log.info("保存OA虚拟步骤: {}", params);
        oaStepApplicationService.saveOavStep(params);
        return R.ok("success");
    }

    /**
     * 获取OA虚拟步骤列表
     * 前端调用: GET /model/getoavsteps
     */
    @GetMapping("/getoavsteps")
    @Operation(summary = "获取OA虚拟步骤列表", description = "获取指定流程的OA虚拟步骤配置列表")
    public R<List<Map<String, Object>>> getOaVSteps(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取OA虚拟步骤列表: procId={}", procId);
        List<Map<String, Object>> vSteps = oaStepApplicationService.getOaVSteps(procId);
        return R.ok(vSteps);
    }

    /**
     * 删除OA虚拟步骤
     * 前端调用: POST /model/deloavstep/{id}
     */
    @PostMapping("/deloavstep/{id}")
    @Operation(summary = "删除OA虚拟步骤", description = "删除指定的OA虚拟步骤")
    public R<Void> deleteOaVStep(
            @Parameter(description = "虚拟步骤ID") @PathVariable String id) {
        log.info("删除OA虚拟步骤: id={}", id);
        oaStepApplicationService.deleteOavStep(id);
        return R.ok("success");
    }

    // ========== 工作名称表达式配置 ==========

    /**
     * 保存工作名称表达式
     * 前端调用: POST /model/saveWorkNameExpression
     */
    @PostMapping("/saveWorkNameExpression")
    @Operation(summary = "保存工作名称表达式", description = "保存工作名称表达式配置")
    public R<Void> saveWorkNameExpression(@RequestBody Map<String, Object> params) {
        log.info("保存工作名称表达式: {}", params);
        workNameApplicationService.saveWorkNameExpression(params);
        return R.ok("success");
    }

    /**
     * 获取工作名称表达式列表
     * 前端调用: GET /model/getWorkNameExpressions
     */
    @GetMapping("/getWorkNameExpressions")
    @Operation(summary = "获取工作名称表达式列表", description = "获取指定流程的工作名称表达式列表")
    public R<List<Map<String, Object>>> getWorkNameExpressions(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取工作名称表达式列表: procId={}", procId);
        List<Map<String, Object>> expressions = workNameApplicationService.getExpressions(procId);
        return R.ok(expressions);
    }

    /**
     * 获取默认工作名称表达式
     * 前端调用: GET /model/getDefaultWorkNameExpression
     */
    @GetMapping("/getDefaultWorkNameExpression")
    @Operation(summary = "获取默认工作名称表达式", description = "获取指定流程的默认工作名称表达式")
    public R<Map<String, Object>> getDefaultWorkNameExpression(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取默认工作名称表达式: procId={}", procId);
        Map<String, Object> expression = workNameApplicationService.getDefaultExpression(procId);
        return R.ok(expression);
    }

    /**
     * 删除工作名称表达式
     * 前端调用: DELETE /model/deleteWorkNameExpression
     */
    @DeleteMapping("/deleteWorkNameExpression")
    @Operation(summary = "删除工作名称表达式", description = "删除指定的工作名称表达式")
    public R<Void> deleteWorkNameExpression(
            @Parameter(description = "表达式ID") @RequestParam Long id) {
        log.info("删除工作名称表达式: id={}", id);
        workNameApplicationService.deleteExpression(id);
        return R.ok("success");
    }

    /**
     * 批量保存工作名称表达式
     * 前端调用: POST /model/batchSaveWorkNameExpression
     */
    @PostMapping("/batchSaveWorkNameExpression")
    @Operation(summary = "批量保存工作名称表达式", description = "批量保存工作名称表达式配置")
    public R<Void> batchSaveWorkNameExpression(
            @RequestBody List<Map<String, Object>> expressions) {
        log.info("批量保存工作名称表达式: count={}", expressions.size());
        for (Map<String, Object> expr : expressions) {
            workNameApplicationService.saveWorkNameExpression(expr);
        }
        return R.ok("success");
    }
}
