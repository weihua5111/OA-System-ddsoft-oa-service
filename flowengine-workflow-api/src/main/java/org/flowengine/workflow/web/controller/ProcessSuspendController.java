package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.service.ProcessSuspendApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 流程实例挂起控制器
 * 提供流程实例挂起/恢复相关API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/api/workflow/instance")
@RequiredArgsConstructor
@Tag(name = "流程挂起管理", description = "流程实例挂起/恢复API")
public class ProcessSuspendController {

    private final ProcessSuspendApplicationService suspendService;

    /**
     * 挂起流程实例
     * 接口路径：POST /api/workflow/instance/{instanceId}/suspend
     *
     * @param instanceId 流程实例ID
     * @param request 挂起请求
     * @return 挂起响应
     */
    @PostMapping("/{instanceId}/suspend")
    @Operation(summary = "挂起流程实例",
               description = "挂起指定的流程实例，只有流程发起人可以挂起")
    public R<SuspendResponse> suspendProcess(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @Validated @RequestBody SuspendRequest request) {
        // 20261017-R2B(R2-043)：忽略 body 中可伪造的 userId，权限比较基准改取登录态
        Long currentUserId = LoginHelper.getUserId();
        SuspendRequest safeRequest = new SuspendRequest(currentUserId, request.userName(), request.reason());
        log.info("挂起流程: instanceId={}, userId={}", instanceId, currentUserId);
        return R.ok(suspendService.suspendProcessInstance(instanceId, safeRequest));
    }

    /**
     * 恢复流程实例
     * 接口路径：POST /api/workflow/instance/{instanceId}/activate
     *
     * @param instanceId 流程实例ID
     * @param request 恢复请求
     * @return 恢复响应
     */
    @PostMapping("/{instanceId}/activate")
    @Operation(summary = "恢复流程实例",
               description = "恢复已挂起的流程实例，只有挂起人可以恢复")
    public R<ActivateResponse> activateProcess(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @Validated @RequestBody ActivateRequest request) {
        // 20261017-R2B(R2-043)：忽略 body 中可伪造的 userId，权限比较基准改取登录态
        Long currentUserId = LoginHelper.getUserId();
        ActivateRequest safeRequest = new ActivateRequest(currentUserId, request.userName(), request.reason());
        log.info("恢复流程: instanceId={}, userId={}", instanceId, currentUserId);
        return R.ok(suspendService.activateProcessInstance(instanceId, safeRequest));
    }

    /**
     * 获取挂起状态
     * 接口路径：GET /api/workflow/instance/{instanceId}/suspend-status
     *
     * @param instanceId 流程实例ID
     * @return 挂起状态响应
     */
    @GetMapping("/{instanceId}/suspend-status")
    @Operation(summary = "获取挂起状态",
               description = "获取指定流程实例的挂起状态")
    public R<SuspendStatusResponse> getSuspendStatus(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId) {
        log.debug("查询挂起状态: instanceId={}", instanceId);
        return R.ok(suspendService.getSuspendStatus(instanceId));
    }
}
