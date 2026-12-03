package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.expression.dto.ExpressionTemplateDTO;
import org.flowengine.workflow.application.expression.dto.ExpressionVariableDTO;
import org.flowengine.workflow.application.workflow.dto.PreviewExpressionDTO;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.application.workflow.dto.WorkNameExpressionDTO;
import org.flowengine.workflow.application.workflow.service.WorkflowExpressionService;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 工作名称表达式控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/expression")
@Tag(name = "工作名称表达式", description = "工作名称表达式相关接口")
@SaCheckLogin
public class WorkflowExpressionController {

    private final WorkflowExpressionService expressionService;

    @GetMapping("/workname")
    @Operation(summary = "获取工作名称表达式", description = "根据流程定义ID获取工作名称表达式")
    public R<WorkNameExpressionDTO> getByProcId(
            @Parameter(description = "流程定义ID") @RequestParam String procId) {
        return R.ok(expressionService.getByProcId(procId));
    }

    @PostMapping("/workname/save")
    @Operation(summary = "保存工作名称表达式", description = "保存或更新工作名称表达式；前端仅在 data.saved===true 时弹成功")
    public R<SaveResult> saveWorkNameExpression(@RequestBody WorkNameExpressionDTO dto) {
        // 改写任意 procId 标题表达式属管理动作，flow:expression:edit 未注册，内联管理员守卫
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理流程标题表达式，请联系管理员");
        }
        SaveResult result = expressionService.saveWorkNameExpression(dto);
        if (result.isSaved()) {
            return R.ok(result);
        }
        // Service 抛 IllegalStateException 会触发全局异常；这里兜底处理返回 saved=false 的情况
        log.warn("保存工作名称表达式未真存: procId={}, result={}", dto.getProcId(), result);
        return new R<>(R.FAIL_CODE, "保存失败：数据库未确认写入", result);
    }

    @GetMapping("/variables")
    @Operation(summary = "获取变量列表", description = "获取表达式支持的变量列表")
    public R<List<ExpressionVariableDTO>> getVariables(
            @Parameter(description = "流程定义ID") @RequestParam String procId) {
        return R.ok(expressionService.getVariables(procId));
    }

    @GetMapping("/templates")
    @Operation(summary = "获取模板列表", description = "获取预定义的表达式模板列表")
    public R<List<ExpressionTemplateDTO>> getTemplates() {
        return R.ok(expressionService.getTemplates());
    }

    @PostMapping("/preview")
    @Operation(summary = "预览表达式", description = "预览表达式渲染结果")
    public R<String> preview(@RequestBody PreviewExpressionDTO dto) {
        return new R<>(R.SUCCESS_CODE, "success", expressionService.preview(dto));
    }
}
