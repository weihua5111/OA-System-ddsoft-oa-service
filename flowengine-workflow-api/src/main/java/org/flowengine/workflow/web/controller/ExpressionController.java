package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.expression.ExpressionApplicationService;
import org.flowengine.workflow.application.expression.dto.ExpressionPreviewRequest;
import org.flowengine.workflow.application.expression.dto.ExpressionPreviewResponse;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 表达式 Controller
 * API前缀: /workflow/definition/expression
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/definition/expression")
@Tag(name = "表达式管理", description = "流程表达式配置相关接口")
@SaCheckLogin
public class ExpressionController {

    private final ExpressionApplicationService expressionApplicationService;

    /**
     * 获取表达式变量列表
     */
    @GetMapping("/variables")
    @Operation(summary = "获取表达式变量列表", description = "获取所有可用的表达式变量")
    public R<Map<String, Object>> getVariables(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String definitionId) {
        log.info("获取表达式变量列表");
        var result = expressionApplicationService.getExpressionVariables(definitionId);
        return R.ok(Map.of("list", result));
    }

    /**
     * 获取表达式模板列表
     */
    @GetMapping("/templates")
    @Operation(summary = "获取表达式模板列表", description = "获取所有可用的表达式模板")
    public R<Map<String, Object>> getTemplates() {
        log.info("获取表达式模板列表");
        var result = expressionApplicationService.getExpressionTemplates();
        return R.ok(Map.of("list", result));
    }

    /**
     * 预览表达式结果
     */
    @PostMapping("/preview")
    @Operation(summary = "预览表达式结果", description = "预览表达式结果")
    public R<ExpressionPreviewResponse> preview(
            @Parameter(description = "表达式预览请求") @RequestBody ExpressionPreviewRequest request) {
        log.info("预览表达式结果");
        var result = expressionApplicationService.previewExpression(request);
        return R.ok(result);
    }
}
