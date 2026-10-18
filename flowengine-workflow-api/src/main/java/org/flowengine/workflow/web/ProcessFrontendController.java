package org.flowengine.workflow.web;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.TaskVO;
import org.flowengine.workflow.application.workflow.service.*;
import org.flowengine.common.result.R;
import org.flowengine.workflow.common.annotation.Idempotent;
import org.flowengine.workflow.web.support.CurrentUser;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 流程任务前端适配控制器
 * 将 /workflow/task/* 适配为前端需要的 /process/*
 * 高性能设计：支持高并发，使用缓存和异步处理
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/process")
@Lazy(false)  // 关键工作流Controller，立即初始化确保前端连接时立即可用
@Tag(name = "流程任务(前端适配)", description = "URL与前端保持一致，高性能支持高并发")
public class ProcessFrontendController {

    private final TaskApplicationService taskApplicationService;
    private final InstFavoriteApplicationService instFavoriteApplicationService;
    private final ProcessApplicationService processApplicationService;
    private final ProcessInfoApplicationService processInfoApplicationService;
    private final ProcessMonitorApplicationService processMonitorApplicationService;
    private final WorkflowCacheService workflowCacheService;

    // ==================== URL兼容接口（前端无需修改） ====================

    /**
     * 待办任务列表 - 兼容前端 /process/tasks
     */
    @GetMapping("/tasks")
    @Operation(summary = "待办任务列表（兼容）", description = "前端旧URL，无需修改")
    public R<?> tasks(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("待办任务列表(Tasks): userId={}", me);
        return tasklist(me);
    }

    /**
     * 待办任务列表
     */
    @GetMapping("/tasklist")
    @Operation(summary = "待办任务列表", description = "获取当前用户的待办任务")
    public R<?> tasklist(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("待办任务列表: userId={}", me);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        return R.ok(taskApplicationService.getMyTasks(me));
    }

    /**
     * 已办任务列表
     */
    @GetMapping("/donetasklist")
    @Operation(summary = "已办任务列表", description = "获取当前用户的已办任务")
    public R<Map<String, Object>> donetasklist(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "页码") @RequestParam(defaultValue = "0") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer size) {
        log.info("已办任务列表: userId={}", me);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        int offset = page * size;
        List<TaskVO> list = taskApplicationService.getMyDoneTasks(me, offset, size);
        long total = taskApplicationService.getMyDoneTasksCount(me);
        return R.ok(Map.of("list", list, "total", total));
    }

    /**
     * 任务详情
     */
    @GetMapping("/taskinfo")
    @Operation(summary = "任务详情")
    public R<TaskVO> taskinfo(
            @Parameter(description = "任务ID") @RequestParam String taskId) {
        return R.ok(taskApplicationService.getTaskDetail(taskId));
    }

    /**
     * 提交任务
     */
    @PostMapping("/submit")
    @Operation(summary = "提交任务", description = "完成任务并提交")
    @Idempotent(key = "#dto.getTaskId() + ':' + T(org.flowengine.common.satoken.utils.LoginHelper).getUserId()",
                scope = "wf:complete",
                expireSeconds = 30,
                message = "任务正在提交中，请勿重复提交")
    public R<Void> submit(@Validated @RequestBody TaskActionDTO dto) {
        log.info("提交任务: taskId={}", dto.getTaskId());
        taskApplicationService.completeTask(dto.getTaskId(), dto);
        return R.ok();
    }

    /**
     * 退回上一步
     */
    @PostMapping("/backPrevStep")
    @Operation(summary = "退回上一步")
    public R<Void> backPrevStep(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("退回上一步: taskId={}", taskId);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        taskApplicationService.rejectTask(taskId, opinion, me);
        return R.ok();
    }

    /**
     * 获取下一步骤
     * 返回完整数据包含 sponsorsOffice/participantsOffice/copyUserOffice
     * 供前端 StepSelector 组件使用
     */
    @GetMapping("/nextstep")
    @Operation(summary = "获取下一步骤", description = "返回步骤信息及主办人/经办人/抄送人数据")
    public R<List<NextStepVO>> nextstep(
            @Parameter(description = "任务ID") @RequestParam String taskId) {
        return R.ok(taskApplicationService.getNextSteps(taskId, (Map<String, Object>) null));
    }

    /**
     * 会签提交
     */
    @PostMapping("/stepSignSubmit")
    @Operation(summary = "会签提交")
    public R<Void> stepSignSubmit(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "目标用户") @RequestParam String targetUserId,
            @Parameter(description = "会签类型") @RequestParam(defaultValue = "parallel") String signType,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("会签提交: instId={}, stepId={}", instId, stepId);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        taskApplicationService.addSign(instId, stepId, targetUserId, signType, me);
        return R.ok();
    }

    /**
     * 委托任务
     */
    @PostMapping("/delegate")
    @Operation(summary = "委托任务")
    public R<Void> delegate(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户") @RequestParam String targetUserId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("委托任务: taskId={}, targetUserId={}", taskId, targetUserId);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        taskApplicationService.delegateTask(taskId, targetUserId, me);
        return R.ok();
    }

    /**
     * 撤回流程
     */
    @PostMapping("/withdraw")
    @Operation(summary = "撤回流程")
    public R<Void> withdraw(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("撤回流程: instId={}", instId);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        taskApplicationService.withdrawProcess(instId, me, opinion);
        return R.ok();
    }

    // ==================== 收藏接口 ====================

    @PostMapping("/favoriteProcess")
    @Operation(summary = "收藏流程实例")
    public R<Void> favoriteProcess(
            @Parameter(description = "流程实例ID") @RequestParam String procInstId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        log.info("收藏流程: procInstId={}, me={}", procInstId, me);
        instFavoriteApplicationService.favorite(me, procInstId);
        return R.ok();
    }

    @PostMapping("/cancelFavoriteProcess")
    @Operation(summary = "取消收藏流程实例")
    public R<Void> cancelFavoriteProcess(
            @Parameter(description = "流程实例ID") @RequestParam String procInstId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        log.info("取消收藏流程: procInstId={}, me={}", procInstId, me);
        instFavoriteApplicationService.cancelFavorite(me, procInstId);
        return R.ok();
    }

    @GetMapping("/isFavorite")
    @Operation(summary = "检查是否已收藏")
    public R<Boolean> isFavorite(
            @Parameter(description = "流程实例ID") @RequestParam String procInstId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        return R.ok(instFavoriteApplicationService.isFavorite(me, procInstId));
    }

    @GetMapping("/favorite/count")
    @Operation(summary = "获取流程实例收藏数量")
    public R<Long> getFavoriteCount(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        return R.ok(instFavoriteApplicationService.getFavoriteCount(me));
    }

    @GetMapping("/favorite/list")
    @Operation(summary = "获取收藏列表")
    public R<Map<String, Object>> getFavoriteList(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        var list = instFavoriteApplicationService.getFavoriteList(me, keyword, pageNum, pageSize);
        return R.ok(Map.of("list", list));
    }

    // ==================== P1缺失接口补充 ====================

    /**
     * 催办（兼容前端 /process/workFlowInstUrge）
     */
    @GetMapping("/workFlowInstUrge")
    @Operation(summary = "催办流程")
    public R<Void> workFlowInstUrge(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        log.info("催办流程: instId={}, me={}", instId, me);
        processApplicationService.urgeProcess(instId, me, null);
        return R.ok();
    }

    /**
     * 获取关联书签（获取标题）
     */
    @GetMapping("/getTitle")
    @Operation(summary = "获取关联书签")
    public R<Map<String, Object>> getTitle(
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId) {
        log.info("获取关联书签: stepId={}, procId={}, instId={}", stepId, procId, instId);
        String title = workflowCacheService.getProcessTitle(procId, instId);
        return R.ok(Map.of("title", title != null ? title : "流程实例"));
    }
}
