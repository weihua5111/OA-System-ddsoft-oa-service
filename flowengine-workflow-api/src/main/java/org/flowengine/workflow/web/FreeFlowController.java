package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.FreeFlowApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 自由流程控制器
 * 提供自由流程的申请、审批等接口
 */
@Slf4j
@RestController("freeFlowLegacyController")
@RequiredArgsConstructor
@RequestMapping("/freeflow")
@Tag(name = "自由流程管理", description = "自由流程的申请、审批等接口")
@SaCheckLogin
public class FreeFlowController {

    private final FreeFlowApplicationService freeFlowApplicationService;

    /**
     * 获取自由流程列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取自由流程列表", description = "获取所有可用的自由流程定义")
    public R<List<Map<String, Object>>> getFreeFlowList(
            @Parameter(description = "流程状态") @RequestParam(required = false) String status) {
        log.info("获取自由流程列表: status={}", status);
        List<Map<String, Object>> freeFlows = freeFlowApplicationService.getFreeFlowList(status);
        return R.ok(freeFlows);
    }

    /**
     * 申请自由流程
     */
    @PostMapping("/apply")
    @Operation(summary = "申请自由流程", description = "提交自由流程申请")
    public R<String> applyFreeFlow(
            @RequestBody Map<String, Object> params) {
        log.info("申请自由流程: definitionId={}", params.get("definitionId"));
        String instId = freeFlowApplicationService.applyFreeFlow(params);
        return new R<>(R.SUCCESS, "success", instId);
    }

    /**
     * 审批自由流程
     */
    @PostMapping("/approve")
    @Operation(summary = "审批自由流程", description = "审批自由流程申请")
    public R<Void> approveFreeFlow(
            @RequestBody Map<String, Object> params) {
        log.info("审批自由流程: instId={}", params.get("instId"));
        freeFlowApplicationService.approveFreeFlow(params);
        return R.ok("success");
    }

    /**
     * 获取申请记录
     */
    @GetMapping("/apply/list")
    @Operation(summary = "获取申请记录", description = "获取用户的自由流程申请记录")
    public R<List<Map<String, Object>>> getFreeFlowApplyList(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "20") int size) {
        log.info("获取申请记录: userId={}, page={}, size={}", userId, page, size);
        List<Map<String, Object>> applyList = freeFlowApplicationService.getFreeFlowApplyList(userId, page, size);
        return R.ok(applyList);
    }

    /**
     * 获取自由流程详情
     */
    @GetMapping("/detail")
    @Operation(summary = "获取自由流程详情", description = "获取自由流程的详细信息")
    public R<Map<String, Object>> getFreeFlowDetail(
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取自由流程详情: instId={}", instId);
        Map<String, Object> detail = freeFlowApplicationService.getFreeFlowDetail(instId);
        return R.ok(detail);
    }

    /**
     * 取消自由流程申请
     */
    @PostMapping("/cancel")
    @Operation(summary = "取消自由流程", description = "取消自由流程申请")
    public R<Void> cancelFreeFlow(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "取消原因") @RequestParam(required = false) String reason) {
        log.info("取消自由流程: instId={}", instId);
        freeFlowApplicationService.cancelFreeFlow(instId, reason);
        return R.ok("success");
    }
}
