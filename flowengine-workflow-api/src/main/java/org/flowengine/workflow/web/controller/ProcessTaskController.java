package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskQueryDTO;
import org.flowengine.workflow.application.workflow.service.ProcessTaskApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.vo.ProcOpinionVO;
import org.flowengine.workflow.application.workflow.vo.ProcTaskVO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程任务控制器
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/process/task")
@Tag(name = "流程任务管理", description = "流程任务相关接口")
public class ProcessTaskController {

    private final ProcessTaskApplicationService processTaskApplicationService;
    private final TaskApplicationService taskApplicationService;

    @GetMapping("/todo")
    @Operation(summary = "获取待办任务", description = "获取当前用户的待办任务列表")
    public R<List<ProcTaskVO>> getTodoTasks() {
        // 20261015-chenweihua：办理人只能来自服务端认证上下文。
        // 原实现把 assignee 放在 @RequestParam 上交给客户端指定，任何登录用户都能
        // 传别人的 userId 拉取他人待办 —— 与 X-User-Id 是同一类漏洞，只是换了参数位。
        // 未登录时 userId 为 null，查询条件退化为空集，不会误放行也不会抛错。
        String userId = getCurrentUserId();
        log.info("获取待办任务: userId={}", userId);
        return R.ok(processTaskApplicationService.getTodoTasks(userId));
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "获取任务详情", description = "根据任务ID获取任务详情")
    public R<ProcTaskVO> getByTaskId(@Parameter(description = "任务ID") @PathVariable String taskId) {
        return R.ok(processTaskApplicationService.getByTaskId(taskId));
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询任务", description = "分页查询流程任务列表")
    public R<List<ProcTaskVO>> queryPage(@Validated ProcessTaskQueryDTO query) {
        return R.ok(processTaskApplicationService.queryPage(query));
    }

    @PostMapping("/claim")
    @Operation(summary = "签收任务", description = "签收指定的待办任务")
    public R<Void> claim(@Parameter(description = "任务ID") @RequestParam String taskId) {
        // 20261015-chenweihua：签收人只能来自认证上下文。
        // 原实现把 userId 放在 @RequestParam 上，而 ProcessTaskApplicationService.claim
        // 会把它同时写进 Flowable（taskService.claim）与 fe_wf_task.assignee ——
        // 也就是任意登录用户可以代任意他人签收任意任务，比"看别人待办"更进一步。
        String userId = getCurrentUserId();
        if (userId == null || userId.isBlank()) {
            log.warn("签收任务被拒绝：认证上下文中未获取到登录用户, taskId={}", taskId);
            throw new org.flowengine.common.exception.BusinessException("无法识别当前用户，请重新登录后再签收任务");
        }
        log.info("签收任务请求: taskId={}, userId={}", taskId, userId);
        processTaskApplicationService.claim(taskId, userId);
        return R.ok();
    }

    @PostMapping("/complete")
    @Operation(summary = "完成任务", description = "完成任务并提交审批意见")
    public R<Void> complete(@Validated @RequestBody ProcessTaskActionDTO dto) {
        String userId = getCurrentUserId();
        log.info("完成任务请求: taskId={}, action={}, userId={}", dto.getTaskId(), dto.getActionType(), userId);
        processTaskApplicationService.complete(dto, userId);
        return R.ok();
    }

    /**
     * 20261015-chenweihua：取当前登录用户 ID（<b>数字主键</b>）；登录态异常时返回 null。
     *
     * <p>20261015-chenweihua 自审修正口径：原先直接返回 {@code StpUtil.getLoginIdAsString()}，
     * 那是 Sa-Token 登录标识，形如 {@code sys_user:1}。而本类两个下游都按<b>数字用户 ID</b> 存取：
     * {@code ProcessTaskApplicationService.claim} 把它写进 {@code fe_wf_task.assignee}，
     * 随后 {@code FlowableTaskEventListener} 又把 Flowable 的 {@code taskInfo.getAssignee()}
     * 原样回写 —— 一次签收就把 {@code sys_user:1} 扩散进引擎数据格式。
     * 全系统规范口径见 {@code TaskSupportService.resolveLoginUserId()}：剥掉 {@code sys_user:} 前缀，
     * 取不到时回退 {@code LoginHelper.getUserId()}。
     */
    private String getCurrentUserId() {
        try {
            Long userId = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            return userId == null ? null : String.valueOf(userId);
        } catch (Exception e) {
            return null;
        }
    }

    @GetMapping("/instance/{instId}/opinions")
    @Operation(summary = "获取意见列表", description = "获取流程实例的意见列表")
    public R<List<ProcOpinionVO>> getOpinionList(
            @Parameter(description = "流程实例ID") @PathVariable String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        return R.ok(processTaskApplicationService.getOpinions(instId, stepId));
    }
}
