package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.ConditionExpressionApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 条件表达式 Controller
 * API前缀: /workflow/definition/condition
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/definition/condition")
@Tag(name = "条件表达式管理", description = "流程条件表达式配置相关接口")
@SaCheckLogin
public class ConditionExpressionController {

    private final ConditionExpressionApplicationService conditionExpressionApplicationService;

    /**
     * 获取条件表达式列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取条件表达式列表", description = "获取所有可用的条件表达式列表")
    public R<Map<String, Object>> list(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String definitionId) {
        log.info("获取条件表达式列表: definitionId={}", definitionId);
        var result = conditionExpressionApplicationService.getConditionExpressionList(definitionId);
        return R.ok(Map.of("list", result));
    }

    /**
     * 根据步骤ID获取条件表达式列表
     */
    @GetMapping("/by-step")
    @Operation(summary = "根据步骤获取条件表达式", description = "根据步骤ID获取条件表达式列表")
    public R<Map<String, Object>> listByStep(
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        log.info("根据步骤获取条件表达式: stepId={}", stepId);
        var result = conditionExpressionApplicationService.listByStepId(stepId);
        return R.ok(Map.of("list", result));
    }

    /**
     * 校验条件表达式
     */
    @PostMapping("/validate")
    @Operation(summary = "校验条件表达式", description = "校验条件表达式语法是否正确")
    public R<Map<String, Object>> validate(
            @Parameter(description = "条件表达式内容") @RequestBody Map<String, String> request) {
        String expression = request.get("expression");
        log.info("校验条件表达式: expression={}", expression);
        var result = conditionExpressionApplicationService.validateExpression(expression);
        return R.ok(Map.of("valid", result.isValid(), "message", result.getMessage() != null ? result.getMessage() : ""));
    }
}
