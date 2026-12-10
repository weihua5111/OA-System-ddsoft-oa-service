package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.HistoryStepDTO;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.TaskDetailDTO;
import org.flowengine.workflow.application.workflow.dto.TaskVO;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskCompleteRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.idempotent.annotation.Idempotent;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 任务控制器 - 对应 flowsvc 的 StepController
 * 提供任务办理相关的完整API
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/flow/task")
@Tag(name = "流程任务", description = "流程任务相关接口")
public class WorkflowTaskController {

    private final TaskApplicationService taskApplicationService;

    @GetMapping("/todo")
    @Operation(summary = "获取待办任务", description = "获取当前用户的待办任务列表")
    public R<?> getMyTasks(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("获取待办任务: userId={}", userId);
        return R.ok(taskApplicationService.getMyTasks(userId));
    }

    @GetMapping("/done")
    @Operation(summary = "获取已办任务", description = "获取当前用户的已办任务列表")
    public R<Map<String, Object>> getMyDoneTasks(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "0") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer size) {
        log.info("获取已办任务: userId={}", userId);
        int offset = page * size;
        List<TaskVO> list = taskApplicationService.getMyDoneTasks(userId, offset, size);
        long total = taskApplicationService.getMyDoneTasksCount(userId);
        return R.ok(Map.of("list", list, "total", total));
    }

    @GetMapping("/done/count")
    @Operation(summary = "获取已办任务数量", description = "获取当前用户的已办任务数量")
    public R<Long> getMyDoneTasksCount(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.getMyDoneTasksCount(userId));
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "获取任务详情", description = "根据任务ID获取任务详情")
    public R<TaskVO> getTaskDetail(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        return R.ok(taskApplicationService.getTaskDetail(taskId));
    }

    @GetMapping("/instance/{instId}")
    @Operation(summary = "获取实例任务列表", description = "获取指定流程实例的所有任务")
    public R<?> getTasksByInstance(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        return R.ok(taskApplicationService.getTasksByInstance(instId));
    }

    @GetMapping("/instance/{instId}/opinions")
    @Operation(summary = "获取意见列表", description = "获取流程实例的意见列表")
    public R<List<OpinionVO>> getOpinionList(
            @Parameter(description = "流程实例ID") @PathVariable String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        return R.ok(taskApplicationService.getOpinionList(instId, stepId));
    }

    @GetMapping("/{taskId}/next-steps")
    @Operation(summary = "获取下一节点（含用户数据）", description = "获取任务的下一可用节点，包含主办人/经办人/抄送人数据")
    public R<List<NextStepVO>> getNextSteps(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Parameter(description = "流程变量") @RequestParam(required = false) Map<String, Object> variables) {
        log.info("获取下一节点: taskId={}", taskId);
        return R.ok(taskApplicationService.getNextSteps(taskId, variables));
    }

    @GetMapping("/{taskId}/next-steps/map")
    @Operation(summary = "获取下一节点（Map格式，兼容）", description = "兼容旧接口，返回Map结构")
    public R<List<Map<String, Object>>> getNextStepsAsMap(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Parameter(description = "流程变量") @RequestParam(required = false) Map<String, Object> variables) {
        log.info("获取下一节点(Map格式): taskId={}", taskId);
        return R.ok(taskApplicationService.getNextStepsAsMap(taskId, variables));
    }

    @PostMapping("/claim")
    @Operation(summary = "签收任务", description = "签收指定的待办任务")
    @Idempotent(key = "#taskId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:claim",
                expireSeconds = 30,
                message = "任务正在签收中，请勿重复提交")
    public R<Void> claimTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.claimTask(taskId, userId);
        return R.ok("success");
    }

    @PostMapping("/complete")
    @Operation(summary = "完成任务", description = "完成任务并提交审批意见")
    @Idempotent(key = "#dto.getTaskId() + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:complete",
                expireSeconds = 30,
                message = "任务正在提交中，请勿重复提交")
    public R<Void> completeTask(
            @Validated @RequestBody TaskActionDTO dto) {
        taskApplicationService.completeTask(dto.getTaskId(), dto);
        return R.ok("success");
    }

    @PostMapping("/delegate")
    @Operation(summary = "委托任务", description = "将任务委托给其他人办理")
    @Idempotent(key = "#taskId + ':' + #targetUserId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:delegate",
                expireSeconds = 30,
                message = "任务正在委托中，请勿重复提交")
    public R<Void> delegateTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.delegateTask(taskId, targetUserId, userId);
        return R.ok("success");
    }

    @PostMapping("/transfer")
    @Operation(summary = "转派任务", description = "将任务转派给其他人")
    @Idempotent(key = "#taskId + ':' + #targetUserId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:transfer",
                expireSeconds = 30,
                message = "任务正在转派中，请勿重复提交")
    public R<Void> transferTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.transferTask(taskId, targetUserId, userId);
        return R.ok("success");
    }

    @PostMapping("/reject")
    @Operation(summary = "驳回任务", description = "驳回当前任务到上一步骤")
    @Idempotent(key = "#taskId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:reject",
                expireSeconds = 30,
                message = "任务正在驳回中，请勿重复提交")
    public R<Void> rejectTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "审批意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.rejectTask(taskId, opinion, userId);
        return R.ok("success");
    }

    @PostMapping("/reject/to-step")
    @Operation(summary = "驳回到指定步骤", description = "将任务驳回到指定的步骤")
    @Idempotent(key = "#taskId + ':' + #targetStepId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:reject-step",
                expireSeconds = 30,
                message = "任务正在驳回中，请勿重复提交")
    public R<Void> rejectToStep(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标步骤ID") @RequestParam String targetStepId,
            @Parameter(description = "审批意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.rejectTaskToStep(taskId, targetStepId, opinion, userId);
        return R.ok("success");
    }

    @GetMapping("/{taskId}/rejectable-steps")
    @Operation(summary = "获取可驳回的步骤", description = "获取当前任务可以驳回到的所有步骤")
    public R<List<Map<String, Object>>> getRejectableSteps(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        return R.ok(taskApplicationService.getRejectableSteps(taskId));
    }

    @PostMapping("/withdraw")
    @Operation(summary = "撤回流程", description = "发起人撤回自己发起的流程")
    @Idempotent(key = "#instId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:withdraw",
                expireSeconds = 30,
                message = "流程正在撤回中，请勿重复提交")
    public R<Void> withdrawProcess(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "撤回意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.withdrawProcess(instId, userId, opinion);
        return R.ok("success");
    }

    @PostMapping("/forward")
    @Operation(summary = "转发任务", description = "将当前任务转发给其他人")
    @Idempotent(key = "#taskId + ':' + #targetUserId + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:forward",
                expireSeconds = 30,
                message = "任务正在转发中，请勿重复提交")
    public R<Void> forwardTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "转发意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.forwardTask(taskId, targetUserId, opinion, userId);
        return R.ok("success");
    }

    @GetMapping("/sign/users")
    @Operation(summary = "获取会签用户", description = "获取指定步骤的会签用户列表")
    public R<List<String>> getSignUsers(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        return R.ok(taskApplicationService.getSignUsers(instId, stepId));
    }

    @GetMapping("/sign/progress")
    @Operation(summary = "获取会签进度", description = "获取指定步骤的会签进度")
    public R<Map<String, Object>> getSignProgress(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        return R.ok(taskApplicationService.getSignProgress(instId, stepId));
    }

    @PostMapping("/add-sign/typed")
    @Operation(summary = "加签(指定类型)", description = "为当前步骤添加会签办理人，支持并行/串行会签")
    public R<String> addSignTyped(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "会签类型: parallel(并行), sequential(串行)") @RequestParam(defaultValue = "parallel") String signType,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.addSign(instId, stepId, targetUserId, signType, userId);
        return new R<>(R.SUCCESS, "加签成功", "加签成功");
    }

    @PostMapping("/remove-sign/typed")
    @Operation(summary = "减签(带意见)", description = "移除会签中的某个办理人，支持记录意见")
    public R<String> removeSignTyped(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "减签意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.removeSign(taskId, targetUserId, opinion, userId);
        return new R<>(R.SUCCESS, "减签成功", "减签成功");
    }

    @PostMapping("/add-sign")
    @Operation(summary = "加签", description = "为当前步骤添加办理人")
    public R<String> addSign(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.addSign(instId, stepId, targetUserId, userId);
        return new R<>(R.SUCCESS, "加签成功", "加签成功");
    }

    @PostMapping("/remove-sign")
    @Operation(summary = "减签", description = "移除会签中的某个办理人")
    public R<String> removeSign(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId) {
        taskApplicationService.removeSign(taskId, targetUserId, userId);
        return new R<>(R.SUCCESS, "减签成功", "减签成功");
    }

    // ==================== 任务办理页面专用接口 ====================

    @GetMapping("/{taskId}/detail")
    @Operation(summary = "获取任务办理详情", description = "获取任务的完整信息，包含表单配置、流程变量、审批历史等")
    public R<TaskDetailDTO> getTaskDetailForHandle(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        log.info("获取任务办理详情: taskId={}", taskId);
        return R.ok(taskApplicationService.getTaskDetailForHandle(taskId));
    }

    @GetMapping("/{taskId}/variables")
    @Operation(summary = "获取任务变量", description = "获取任务的流程变量，用于填充表单")
    public R<Map<String, Object>> getTaskVariables(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        log.info("获取任务变量: taskId={}", taskId);
        return R.ok(taskApplicationService.getTaskVariables(taskId));
    }

    @GetMapping("/{taskId}/history")
    @Operation(summary = "获取任务审批历史", description = "获取任务的审批历史，用于展示时间线")
    public R<List<HistoryStepDTO>> getTaskHistory(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        log.info("获取任务审批历史: taskId={}", taskId);
        return R.ok(taskApplicationService.getTaskHistory(taskId));
    }

    @PostMapping("/{taskId}/handle/complete")
    @Operation(summary = "完成任务办理", description = "完成任务并提交表单数据")
    public R<Void> handleComplete(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Validated @RequestBody TaskCompleteRequest request) {
        log.info("完成任务办理: taskId={}, comment={}", taskId, request.getComment());
        taskApplicationService.handleCompleteTask(taskId, request);
        return R.ok("success");
    }

    @PostMapping("/{taskId}/handle/delegate")
    @Operation(summary = "转交任务", description = "将任务转交给其他人处理")
    public R<Void> handleDelegate(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Validated @RequestBody TaskDelegateRequest request) {
        log.info("转交任务: taskId={}, targetUserId={}", taskId, request.getUserId());
        taskApplicationService.handleDelegateTask(taskId, request);
        return R.ok("success");
    }

    @PostMapping("/{taskId}/handle/back")
    @Operation(summary = "退回任务", description = "将任务退回给上一个节点")
    public R<Void> handleBack(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Validated @RequestBody TaskBackRequest request) {
        log.info("退回任务: taskId={}, targetStepKey={}", taskId, request.getTargetStepKey());
        taskApplicationService.handleBackTask(taskId, request);
        return R.ok("success");
    }

    @PostMapping("/{taskId}/handle/reject")
    @Operation(summary = "驳回任务", description = "驳回当前任务到发起人")
    @SaCheckPermission("workflow:task:reject")
    public R<Void> handleReject(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Validated @RequestBody TaskRejectRequest request) {
        log.info("驳回任务: taskId={}, opinion={}", taskId, request.getOpinion());
        taskApplicationService.handleRejectTask(taskId, request);
        return R.ok("success");
    }

    // ==================== 临时会签人接口 ====================

    @PostMapping("/add-temp-sign")
    @Operation(summary = "添加临时会签人", description = "在会签场景下动态增加临时签收人")
    @SaCheckPermission("workflow:task:addTempSign")
    public R<String> addTempSignUser(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "添加意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "当前用户ID（可忽略，服务端以登录态为准）") @RequestParam(required = false) String userId) {
        log.info("添加临时会签人: taskId={}, targetUserId={}", taskId, targetUserId);
        // 开发时间：2026-09-11 — 优先登录态，忽略客户端伪造 userId
        String operatorId = null;
        try {
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                operatorId = String.valueOf(uid);
            }
        } catch (Exception ignore) {
            // fallback
        }
        if (operatorId == null || operatorId.isBlank()) {
            operatorId = userId;
        }
        String result = taskApplicationService.addTempSignUser(taskId, targetUserId, operatorId, opinion);
        return new R<>(R.SUCCESS, result, result);
    }

    @GetMapping("/temp-sign/list")
    @Operation(summary = "获取临时会签人列表", description = "获取流程实例的临时会签人列表")
    @SaCheckPermission("workflow:task:query")
    public R<List<?>> getTempSignUsers(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        return R.ok(taskApplicationService.getTempSignUsers(instId, stepId));
    }

    @GetMapping("/temp-sign/pending")
    @Operation(summary = "获取临时会签待办", description = "获取用户的临时会签待办任务")
    @SaCheckPermission("workflow:task:query")
    public R<List<?>> getPendingTempSignTasks(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.getPendingTempSignTasks(userId));
    }

    @GetMapping("/temp-sign/pending/count")
    @Operation(summary = "获取临时会签待办数量", description = "获取用户待处理的临时会签任务数量")
    @SaCheckPermission("workflow:task:query")
    public R<Long> countPendingTempSignTasks(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.countPendingTempSignTasks(userId));
    }

    // ==================== 转发任务接口 ====================

    @PostMapping("/forward/with-record")
    @Operation(summary = "转发任务（保留原办理人）", description = "任务转给其他人但保留原办理记录，原办理人仍然保留办理权限")
    @SaCheckPermission("workflow:task:forward")
    public R<String> forwardTaskWithRecord(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "转发意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String userId,
            @Parameter(description = "是否保留原办理人权限") @RequestParam(defaultValue = "true") Boolean keepOriginalPermission) {
        log.info("转发任务（保留记录）: taskId={}, targetUserId={}, keepOriginal={}", taskId, targetUserId, keepOriginalPermission);
        String result = taskApplicationService.forwardTaskWithRecord(taskId, targetUserId, opinion, userId, keepOriginalPermission);
        return new R<>(R.SUCCESS, result, result);
    }

    @GetMapping("/forward/records")
    @Operation(summary = "获取转发记录列表", description = "获取流程实例的转发记录")
    @SaCheckPermission("workflow:task:query")
    public R<List<?>> getForwardRecords(
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        return R.ok(taskApplicationService.getForwardRecords(instId));
    }

    @GetMapping("/forward/records/task/{taskId}")
    @Operation(summary = "获取任务转发记录", description = "获取指定任务的所有转发记录")
    @SaCheckPermission("workflow:task:query")
    public R<List<?>> getForwardRecordsByTaskId(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        return R.ok(taskApplicationService.getForwardRecordsByTaskId(taskId));
    }

    @GetMapping("/forward/pending")
    @Operation(summary = "获取待处理转发任务", description = "获取用户作为转发目标的待处理任务")
    @SaCheckPermission("workflow:task:query")
    public R<List<?>> getPendingForwardTasks(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.getPendingForwardTasks(userId));
    }

    @GetMapping("/forward/original")
    @Operation(summary = "获取原办理人转发记录", description = "获取用户作为原办理人的转发任务（保留权限的）")
    @SaCheckPermission("workflow:task:query")
    public R<List<?>> getForwardRecordsAsOriginal(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.getForwardRecordsAsOriginal(userId));
    }

    @GetMapping("/check/permission")
    @Operation(summary = "检查任务办理权限", description = "检查用户是否有任务办理权限（包括原办理人和转发目标）")
    @SaCheckPermission("workflow:task:query")
    public R<Boolean> checkTaskPermission(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.hasTaskHandlePermission(taskId, userId));
    }
}
