package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.RejectRequest;
import org.flowengine.workflow.application.workflow.dto.RejectResponse;
import org.flowengine.workflow.application.workflow.service.ProcessRejectApplicationService;
import org.flowengine.workflow.application.workflow.vo.BackHistoryVO;
import org.flowengine.workflow.application.workflow.vo.BackableStepVO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程退回控制器
 * 提供流程退回相关API
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/api/workflow/instance")
@RequiredArgsConstructor
@Tag(name = "流程退回管理", description = "流程退回/回退API")
@Validated
public class ProcessRejectController {

    private final ProcessRejectApplicationService processRejectService;

    /**
     * 退回流程（通用退回接口）
     * POST /api/workflow/instance/{instanceId}/reject
     */
    @PostMapping("/{instanceId}/reject")
    @Operation(summary = "退回流程",
               description = "退回流程到发起人/上一步/指定步骤")
    @SaCheckPermission("workflow:reject:add")
    public R<RejectResponse> reject(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @RequestBody @Valid RejectRequest request) {
        log.info("退回流程: instanceId={}, userId={}, rejectType={}",
                instanceId, request.userId(), request.rejectType());
        return R.ok(processRejectService.reject(instanceId, request));
    }

    /**
     * 退回给发起人
     * POST /api/workflow/instance/{instanceId}/reject-to-starter
     */
    @PostMapping("/{instanceId}/reject-to-starter")
    @Operation(summary = "退回给发起人",
               description = "将流程退回给发起人重新处理")
    @SaCheckPermission("workflow:reject:add")
    public R<RejectResponse> rejectToStarter(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "退回意见") @RequestParam(required = false) String opinion) {
        log.info("退回给发起人: instanceId={}, stepId={}, userId={}", instanceId, stepId, userId);
        return R.ok(processRejectService.rejectToStarter(instanceId, stepId, userId, opinion));
    }

    /**
     * 退回上一步
     * POST /api/workflow/instance/{instanceId}/back-prev
     */
    @PostMapping("/{instanceId}/back-prev")
    @Operation(summary = "退回上一步",
               description = "将流程退回给上一个审批人")
    @SaCheckPermission("workflow:reject:add")
    public R<RejectResponse> backToPrevStep(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "退回意见") @RequestParam(required = false) String opinion) {
        log.info("退回上一步: instanceId={}, stepId={}, userId={}", instanceId, stepId, userId);
        return R.ok(processRejectService.rejectToPrevStep(instanceId, stepId, userId, opinion));
    }

    /**
     * 退回指定步骤
     * POST /api/workflow/instance/{instanceId}/back-step
     */
    @PostMapping("/{instanceId}/back-step")
    @Operation(summary = "退回指定步骤",
               description = "将流程退回给指定的步骤")
    @SaCheckPermission("workflow:reject:add")
    public R<RejectResponse> backToStep(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @Parameter(description = "当前步骤ID") @RequestParam String stepId,
            @Parameter(description = "目标步骤ID") @RequestParam String targetStepId,
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "退回意见") @RequestParam(required = false) String opinion) {
        log.info("退回指定步骤: instanceId={}, stepId={}, targetStepId={}, userId={}",
                instanceId, stepId, targetStepId, userId);
        return R.ok(processRejectService.rejectToStep(instanceId, stepId, targetStepId, userId, opinion));
    }

    /**
     * 获取退回历史
     * GET /api/workflow/instance/{instanceId}/back-history
     */
    @GetMapping("/{instanceId}/back-history")
    @Operation(summary = "获取退回历史",
               description = "获取指定实例的所有退回记录")
    @SaCheckPermission("workflow:reject:query")
    public R<List<BackHistoryVO>> getBackHistory(
            @Parameter(description = "实例ID") @PathVariable String instanceId) {
        log.debug("获取退回历史: instanceId={}", instanceId);
        return R.ok(processRejectService.getBackHistory(instanceId));
    }

    /**
     * 获取可退回步骤列表
     * GET /api/workflow/instance/{instanceId}/backable-steps
     */
    @GetMapping("/{instanceId}/backable-steps")
    @Operation(summary = "获取可退回步骤列表",
               description = "获取当前步骤可以退回的所有步骤")
    @SaCheckPermission("workflow:reject:query")
    public R<List<BackableStepVO>> getBackableSteps(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @Parameter(description = "当前步骤ID") @RequestParam String stepId) {
        log.debug("获取可退回步骤: instanceId={}, stepId={}", instanceId, stepId);
        return R.ok(processRejectService.getBackableSteps(instanceId, stepId));
    }
}
