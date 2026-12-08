package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.dto.CcSaveRequest;
import org.flowengine.workflow.application.workflow.dto.UrgeProcessDTO;
import org.flowengine.workflow.application.workflow.service.InstCcApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessOperationService;
import org.flowengine.workflow.application.workflow.service.WorkflowUrgeApplicationService;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * workflow/operation 兼容控制器
 * 对齐前端 task 模块中的催办/抄送相关调用。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/operation/compat"})
@Tag(name = "流程操作(前端兼容)", description = "兼容前端 /workflow/operation/* 调用")
@SaCheckLogin
public class WorkflowOperationCompatController {

    private final WorkflowUrgeApplicationService workflowUrgeApplicationService;
    private final InstCcApplicationService instCcApplicationService;
    private final ProcessOperationService processOperationService;

    @PostMapping("/urge")
    @Operation(summary = "催办流程")
    public R<?> urge(@RequestBody UrgeBody body) {
        String userId = pickUserId(body.getUserId());
        String instId = body.getInstId() != null ? body.getInstId() : body.getInstanceId();
        UrgeProcessDTO dto = new UrgeProcessDTO(instId, null, body.getMessage(), "ALL");
        return R.ok(workflowUrgeApplicationService.workFlowInstUrge(dto, userId));
    }

    @PostMapping("/cc")
    @Operation(summary = "抄送流程")
    public R<?> cc(@RequestBody CcBody body) {
        String userId = pickUserId(body.getUserId());
        CcSaveRequest req = new CcSaveRequest(
                body.getInstId(),
                userId,
                body.getStepId(),
                body.getStepName(),
                body.getTaskId(),
                body.getReason(),
                List.of(body.getTargetUserId())
        );
        return R.ok(instCcApplicationService.addCc(body.getInstId(), req));
    }

    @GetMapping("/cc/my")
    @Operation(summary = "获取我的抄送")
    public R<List<InstCc>> myCc(@RequestParam(required = false) String userId,
                                  @RequestParam(required = false) String type) {
        String me = pickUserId(userId);
        List<InstCc> list = instCcApplicationService.getByUserId(me);
        if ("received".equalsIgnoreCase(type) || type == null || type.isBlank()) {
            return R.ok(list);
        }
        // sent 暂以发起人维度过滤
        return R.ok(list.stream().filter(x -> me.equals(x.getCcFormUserId())).toList());
    }

    @GetMapping("/cc/unread")
    @Operation(summary = "获取未读抄送")
    public R<List<InstCc>> unreadCc(@RequestParam(required = false) String userId) {
        String me = pickUserId(userId);
        List<InstCc> list = instCcApplicationService.getByUserId(me)
                .stream()
                .filter(x -> x.getReadStatus() == null || x.getReadStatus() == 0)
                .toList();
        return R.ok(list);
    }

    @PostMapping("/cc/read/{ccId}")
    @Operation(summary = "标记抄送已阅")
    public R<Void> markCcRead(@PathVariable Long ccId) {
        instCcApplicationService.updateCcReadTimeByCcId(ccId);
        return R.ok("success");
    }

    @PostMapping("/back")
    @Operation(summary = "退回流程")
    public R<Void> back(@RequestBody Map<String, Object> body) {
        String taskId = stringValue(body, "taskId", "id");
        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }

        String opinion = stringValue(body, "opinion", "comment", "reason");
        String userId = pickUserId(stringValue(body, "userId", "me", "operatorId"));

        // 兼容策略：workflow/operation/back 与旧端 /process/backPrevStep 统一复用真实退回服务，
        // 避免兼容入口成功返回但不执行业务动作的“假可用”。
        processOperationService.backToPreviousStep(taskId, opinion, userId);
        return R.ok("success");
    }

    /**
     * 解析操作人。
     *
     * <p>：操作人<b>只</b>认登录态，请求体里的
     * userId / me / operatorId 一律忽略。原实现优先采信客户端传值，
     * 对 back 接口传 {@code operatorId=<他人ID>} 即可冒充他人退回任务。
     */
    private String pickUserId(String clientSupplied) {
        return CurrentUser.id(clientSupplied);
    }

    private String stringValue(Map<String, Object> body, String... keys) {
        for (String key : keys) {
            Object value = body.get(key);
            if (value != null && !value.toString().isBlank()) {
                return value.toString();
            }
        }
        return null;
    }

    @Data
    public static class UrgeBody {
        private String instId;
        private String instanceId;
        private String message;
        private String userId;
    }

    @Data
    public static class CcBody {
        private String instId;
        private String stepId;
        private String stepName;
        private String taskId;
        private String targetUserId;
        private String reason;
        private String userId;
    }
}
