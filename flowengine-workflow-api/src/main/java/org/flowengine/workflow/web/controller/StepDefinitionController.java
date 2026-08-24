package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.step.StepDefinitionApplicationService;
import org.flowengine.workflow.application.step.dto.*;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 步骤定义 Controller —— PR #5 复盘后精简。
 *
 * <p>API前缀: <code>/workflow/step/definition</code>
 *
 * <p><strong>PR #5 清理</strong>：
 * 早期 v3 重构引入的 8 个"兼容"端点（{@code /save-settings /config /button /opinion /attachment /limit /numbering /ledger}
 * 以及 {@code /detail} 的"属性设置兼容"）全部删除 —— 它们仅 {@code log.warn + return OK}，
 * 既无用户调用（前端用 {@code /workflow/step/setting/save}），又存在"假成功"误导前端风险。
 * 真实的步骤属性保存路径：{@code POST /workflow/step/setting/save}（见 {@link StepSettingCommandController}）。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/workflow/step/definition")
@RequiredArgsConstructor
@Tag(name = "步骤定义", description = "流程步骤定义配置相关接口")
public class StepDefinitionController {

    private final StepDefinitionApplicationService stepDefinitionApplicationService;

    /**
     * 获取步骤定义列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取步骤定义列表", description = "根据流程定义ID获取步骤定义列表")
    @SaCheckPermission("workflow:step:query")
    public R<List<StepDefinitionDTO>> getStepDefinitionList(
            @Parameter(description = "流程定义ID", required = true) @RequestParam String definitionId,
            @Parameter(description = "步骤类型") @RequestParam(required = false) String stepType) {
        List<StepDefinitionDTO> result = stepDefinitionApplicationService.list(definitionId, stepType);
        return R.ok(result);
    }

    /**
     * 获取步骤定义详情
     */
    @GetMapping("/{stepId}")
    @Operation(summary = "获取步骤定义详情", description = "根据步骤ID获取步骤定义详情")
    @SaCheckPermission("workflow:step:query")
    public R<StepDefinitionDTO> getStepDefinitionDetail(
            @Parameter(description = "步骤ID", required = true) @PathVariable Long stepId,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String definitionId,
            @Parameter(description = "发起人") @RequestParam(required = false) String starter,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String procid,
            @Parameter(description = "步骤实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "任务ID") @RequestParam(required = false) String taskId) {
        log.info("获取步骤定义详情: stepId={}, definitionId={}, starter={}", stepId, definitionId, starter);
        return R.ok(stepDefinitionApplicationService.getById(String.valueOf(stepId), definitionId, starter, instId, taskId));
    }

    /**
     * 保存步骤定义
     */
    @PostMapping("/save")
    @Operation(summary = "保存步骤定义", description = "保存或更新步骤定义；前端仅在 data.saved===true 时弹成功")
    @SaCheckPermission("workflow:step:edit")
    public R<SaveResult> saveStepDefinition(@Validated @RequestBody StepDefinitionSaveRequest request) {
        log.info("保存步骤定义: definitionId={}, stepKey={}", request.getDefinitionId(), request.getStepKey());
        // Service 在事务内做 UPSERT + 同事务内反查校验，任一不通过即抛 IllegalStateException 触发回滚
        // → 全局异常处理器映射为 R.fail(500, msg)。
        SaveResult result = stepDefinitionApplicationService.save(request);
        return R.ok(result);
    }

    /**
     * 批量保存步骤定义
     */
    @PostMapping("/batch-save")
    @Operation(summary = "批量保存步骤定义", description = "批量保存多个步骤定义；前端仅在 data.saved===true 时弹成功")
    @SaCheckPermission("workflow:step:edit")
    public R<SaveResult> batchSaveStepDefinition(@Validated @RequestBody BatchStepDefinitionSaveRequest request) {
        int size = request.getSteps() == null ? 0 : request.getSteps().size();
        log.info("批量保存步骤定义: definitionId={}, count={}", request.getDefinitionId(), size);
        if (request.getSteps() == null || request.getSteps().isEmpty()) {
            return R.fail("步骤列表不能为空");
        }
        SaveResult result = stepDefinitionApplicationService.batchSave(request);
        return R.ok(result);
    }

    /**
     * 删除步骤定义
     */
    @DeleteMapping("/{stepId}")
    @Operation(summary = "删除步骤定义", description = "根据步骤ID删除步骤定义")
    @SaCheckPermission("workflow:step:remove")
    public R<Void> deleteStepDefinition(
            @Parameter(description = "步骤ID", required = true) @PathVariable Long stepId) {
        log.info("删除步骤定义: stepId={}", stepId);
        stepDefinitionApplicationService.delete(String.valueOf(stepId));
        return R.ok();
    }

    /**
     * 更新步骤排序
     */
    @PutMapping("/sort")
    @Operation(summary = "更新步骤排序", description = "更新流程步骤的排序顺序；前端仅在 data.saved===true 时弹成功")
    @SaCheckPermission("workflow:step:edit")
    public R<SaveResult> updateStepSort(@Validated @RequestBody UpdateStepSortRequest request) {
        log.info("更新步骤排序: definitionId={}, stepIds={}", request.getDefinitionId(), request.getStepIds());
        var sortRequest = new StepSortRequest();
        sortRequest.setDefinitionId(request.getDefinitionId());
        sortRequest.setStepIds(request.getStepIds().stream().map(String::valueOf).collect(java.util.stream.Collectors.toList()));
        // Service 在事务内做排序更新 + 同事务内按 stepId 反查校验；
        // 任一不通过即抛 IllegalStateException 触发回滚。
        SaveResult result = stepDefinitionApplicationService.updateSort(sortRequest);
        return R.ok(result);
    }
}
