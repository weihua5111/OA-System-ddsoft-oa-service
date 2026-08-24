package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.service.InstCcApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.CcSaveRequest;
import org.flowengine.workflow.application.workflow.dto.CcResponse;
import org.flowengine.workflow.application.workflow.dto.CcReadTimeResponse;
import org.flowengine.workflow.application.workflow.vo.CcHistoryVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程抄送控制器
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/workflow/instance")
@RequiredArgsConstructor
@Tag(name = "流程抄送管理", description = "流程抄送相关接口")
public class WorkflowCcController {

    private final InstCcApplicationService instCcApplicationService;

    /**
     * 添加抄送 - POST /api/workflow/instance/{instanceId}/cc
     */
    @PostMapping("/{instanceId}/cc")
    @Operation(summary = "添加抄送", description = "向流程实例添加抄送人")
    @SaCheckPermission("workflow:cc:add")
    public R<CcResponse> addCc(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @RequestBody @Valid CcSaveRequest request) {
        log.info("添加抄送: instanceId={}, userId={}, ccUserIds={}",
                instanceId, request.userId(), request.ccUserIds());
        return R.ok(instCcApplicationService.addCc(instanceId, request));
    }

    /**
     * 获取抄送列表（按实例） - GET /api/workflow/instance/{instanceId}/cc/list
     */
    @GetMapping("/{instanceId}/cc/list")
    @Operation(summary = "获取抄送列表", description = "获取指定实例的抄送记录列表")
    @SaCheckPermission("workflow:cc:query")
    public R<List<CcHistoryVO>> getCcList(
            @Parameter(description = "实例ID") @PathVariable String instanceId) {
        log.info("获取抄送列表: instanceId={}", instanceId);
        return R.ok(instCcApplicationService.getCcHistoryByInstId(instanceId));
    }

    /**
     * 更新抄送阅读时间 - PUT /api/workflow/instance/{instanceId}/cc/read-time
     */
    @PutMapping("/{instanceId}/cc/read-time")
    @Operation(summary = "更新抄送阅读时间", description = "标记抄送记录为已读")
    @SaCheckPermission("workflow:cc:edit")
    public R<CcReadTimeResponse> updateReadTime(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @RequestParam String userId) {
        log.info("更新抄送阅读时间: instanceId={}, userId={}", instanceId, userId);
        return R.ok(instCcApplicationService.updateReadTime(instanceId, userId));
    }

    /**
     * 删除抄送 - DELETE /api/workflow/instance/{instanceId}/cc/{ccId}
     */
    @DeleteMapping("/{instanceId}/cc/{ccId}")
    @Operation(summary = "删除抄送", description = "删除指定的抄送记录")
    @SaCheckPermission("workflow:cc:remove")
    public R<CcResponse> deleteCc(
            @Parameter(description = "实例ID") @PathVariable String instanceId,
            @Parameter(description = "抄送ID") @PathVariable Long ccId) {
        log.info("删除抄送: instanceId={}, ccId={}", instanceId, ccId);
        return R.ok(instCcApplicationService.deleteCc(ccId));
    }
}
