package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.WorkNameApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 工作名称控制器
 * 提供流程实例标题表达式的配置管理接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/work/name")
@Tag(name = "工作名称管理", description = "流程实例标题表达式的配置管理")
@SaCheckLogin
public class WorkNameController {

    private final WorkNameApplicationService workNameApplicationService;

    /**
     * 获取工作名称表达式
     */
    @GetMapping("/expression")
    @Operation(summary = "获取表达式", description = "获取指定流程的工作名称表达式")
    public R<Map<String, Object>> getWorkNameExpression(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取工作名称表达式: procId={}", procId);
        Map<String, Object> expression = workNameApplicationService.getWorkNameExpression(procId);
        return R.ok(expression);
    }

    /**
     * 获取可用变量
     */
    @GetMapping("/variables")
    @Operation(summary = "获取可用变量", description = "获取所有可用的标题变量")
    public R<List<Map<String, Object>>> getAvailableVariables() {
        log.info("获取可用变量");
        List<Map<String, Object>> variables = workNameApplicationService.getAvailableVariables();
        return R.ok(variables);
    }

    /**
     * 保存工作名称表达式
     */
    @PostMapping("/expression")
    @Operation(summary = "保存表达式", description = "保存工作名称表达式配置")
    public R<Void> saveWorkNameExpression(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "表达式") @RequestParam String expression,
            @Parameter(description = "表达式类型") @RequestParam(required = false, defaultValue = "template") String expressionType,
            @Parameter(description = "默认标题") @RequestParam(required = false) String defaultTitle) {
        // 改写流程标题表达式属管理动作，flow:expression:edit 未注册，内联管理员守卫
        assertExpressionAdmin();
        log.info("保存工作名称表达式: procId={}", procId);
        workNameApplicationService.saveWorkNameExpression(procId, expression, expressionType, defaultTitle);
        return R.ok("success");
    }

    /**
     * 预览标题
     */
    @PostMapping("/preview")
    @Operation(summary = "预览标题", description = "预览表达式生成的标题")
    public R<String> previewTitle(
            @Parameter(description = "表达式") @RequestParam String expression,
            @RequestBody(required = false) Map<String, String> variables) {
        log.info("预览标题: expression={}", expression);
        String preview = workNameApplicationService.previewTitle(expression, variables != null ? variables : new java.util.HashMap<>());
        return new R<>(R.SUCCESS, "success", preview);
    }

    /**
     * 验证表达式
     */
    @PostMapping("/validate")
    @Operation(summary = "验证表达式", description = "验证表达式是否有效")
    public R<Map<String, Object>> validateExpression(
            @Parameter(description = "表达式") @RequestParam String expression,
            @Parameter(description = "表达式类型") @RequestParam(required = false, defaultValue = "template") String expressionType) {
        log.info("验证表达式: expression={}", expression);
        Map<String, Object> result = workNameApplicationService.validateExpression(expression, expressionType);
        return R.ok(result);
    }

    /**
     * 批量保存表达式
     */
    @PostMapping("/expression/batch")
    @Operation(summary = "批量保存表达式", description = "批量保存工作名称表达式配置")
    public R<Void> saveWorkNameExpressions(
            @RequestBody List<Map<String, Object>> expressions) {
        // 批量改写表达式属管理动作，内联管理员守卫
        assertExpressionAdmin();
        log.info("批量保存表达式: count={}", expressions.size());
        workNameApplicationService.saveWorkNameExpressions(expressions);
        return R.ok("success");
    }

    /**
     * 删除表达式
     */
    @DeleteMapping("/expression")
    @Operation(summary = "删除表达式", description = "删除指定流程的工作名称表达式")
    public R<Void> deleteWorkNameExpression(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        // 删除表达式属管理动作，内联管理员守卫
        assertExpressionAdmin();
        log.info("删除表达式: procId={}", procId);
        workNameApplicationService.deleteWorkNameExpression(procId);
        return R.ok("success");
    }

    /**
     * 057)：标题表达式写操作，flow:expression:edit 未注册，内联管理员守卫。
     */
    private void assertExpressionAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理流程标题表达式，请联系管理员");
        }
    }
}
