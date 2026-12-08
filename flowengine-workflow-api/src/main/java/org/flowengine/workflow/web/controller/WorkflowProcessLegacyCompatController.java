package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.ProcessInfoApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessOperationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 旧端 /process/* 兼容控制器。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/process")
@Tag(name = "流程操作(旧端兼容)", description = "兼容旧前端 /process/* 入口")
@SaCheckLogin
public class WorkflowProcessLegacyCompatController {

    private final ProcessOperationService processOperationService;
    private final ProcessInfoApplicationService processInfoApplicationService;

    /**
     * 删除定时提交（旧端接口）。
     */
    @PostMapping("/deleteInstTimingSubmit")
    @Operation(summary = "删除定时提交(兼容)")
    public R<Boolean> deleteInstTimingSubmit(@RequestParam String taskId) {
        return R.ok(processOperationService.deleteInstTimingSubmit(taskId));
    }

    /**
     * 联动按钮（旧端接口）。
     *
     * 旧端只传 instId/stepId/buttonKey，这里复用操作服务统一处理并补 userId 兜底。
     */
    @GetMapping("/linkButton")
    @Operation(summary = "联动按钮(兼容)")
    public R<Map<String, Object>> linkButton(@RequestParam String instId,
                                              @RequestParam(required = false) String stepId,
                                              @RequestParam String buttonKey,
                                              @RequestParam(required = false) String userId) {
        String operator = pickUserId(userId);
        log.info("旧端联动按钮兼容调用: instId={}, stepId={}, buttonKey={}, userId={}", instId, stepId, buttonKey, operator);
        return R.ok(processOperationService.linkButton(instId, stepId, buttonKey, operator));
    }

    /**
     * 退回上一步（旧端接口）。
     *
     * 旧端通过 POST + query 参数调用（taskId/opinion/me），这里保持同语义承接，
     * 避免前端在迁移期间因为 body/query 口径差异导致 400。
     */
    @PostMapping("/backPrevStepLegacy")
    @Operation(summary = "退回上一步(兼容)")
    public R<Void> backPrevStep(@RequestParam(required = false) String instId,
                                @RequestParam String taskId,
                                @RequestParam(required = false) String opinion,
                                @RequestParam(required = false, name = "me") String me,
                                @RequestParam(required = false) String userId) {
        String operator = pickUserId(userId != null && !userId.isBlank() ? userId : me);
        log.info("旧端退回上一步兼容调用: instId={}, taskId={}, operator={}", instId, taskId, operator);
        processOperationService.backToPreviousStep(taskId, opinion, operator);
        return R.ok("success");
    }

    /**
     * 获取流程引擎信息（旧端接口）。
     *
     * 旧前端使用 /process/getFlowableInfo 读取模型上下文，迁移期间保持 query 参数口径，
     * 避免旧页仍传 data 字符串时被新接口拒绝。
     */
    @GetMapping("/getFlowableInfo")
    @Operation(summary = "获取流程引擎信息(兼容)")
    public R<Map<String, Object>> getFlowableInfo(@RequestParam(required = false) String modelId,
                                                   @RequestParam(required = false) String data) {
        return R.ok(processInfoApplicationService.getFlowableInfo(modelId, data));
    }

    /**
     * 获取流程日志列表（旧端接口）。
     *
     * 旧端日志组件通过 /process/getFlowLogList 拉取实例日志，这里直接复用操作服务，
     * 保障老页面仍可按 instId 获取审批轨迹。
     */
    @GetMapping("/getFlowLogList")
    @Operation(summary = "获取流程日志列表(兼容)")
    public R<List<Map<String, Object>>> getFlowLogList(@RequestParam String instId,
                                                        @RequestParam(required = false) String stepId) {
        return R.ok(processOperationService.getFlowLogList(instId));
    }

    /**
 * 解析操作人。
 *
 * <p>：操作人<b>只</b>认登录态，客户端传的 userId / me 一律忽略。
 * 原实现是「客户端传了就用客户端的」，意味着对 linkButton、backPrevStep 传
 * {@code userId=<他人ID>} 即可冒充该用户联动按钮或把任务退回其名下，审批链与审计日志一起被污染。
 *
 * <p>同时去掉了取不到登录态时 {@code return "admin"} 的兜底 —— 那是把身份退化成一个
 * 固定的高权限账号，属于比未登录更糟的失败模式。取不到就抛 {@code NotLoginException}，由全局处理器转 401。
 */
    private String pickUserId(String clientSupplied) {
        return CurrentUser.id(clientSupplied);
    }
}
