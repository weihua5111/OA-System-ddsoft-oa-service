package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.FreeFlowApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 自由流程控制器（前端兼容）
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/workflow/freeflow")
@Tag(name = "自由流程", description = "自由流程发起与审批")
@SaCheckLogin
public class FreeFlowController {

    private final FreeFlowApplicationService freeFlowApplicationService;

    @GetMapping("/list")
    @Operation(summary = "自由流程列表")
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        return R.ok(freeFlowApplicationService.getFreeFlowList(status));
    }

    @PostMapping("/apply")
    @Operation(summary = "发起自由流程")
    public R<Map<String, Object>> apply(@RequestBody Map<String, Object> params) {
        String instId = freeFlowApplicationService.applyFreeFlow(params);
        return R.ok(Map.of("instId", instId));
    }

    @PostMapping("/approve")
    @Operation(summary = "审批自由流程")
    public R<Void> approve(@RequestBody Map<String, Object> params) {
        freeFlowApplicationService.approveFreeFlow(params);
        return R.ok("success");
    }

    @GetMapping("/apply-list")
    @Operation(summary = "我的自由流程申请记录")
    public R<List<Map<String, Object>>> applyList(@RequestParam String userId,
                                                   @RequestParam(defaultValue = "1") Integer page,
                                                   @RequestParam(defaultValue = "20") Integer size) {
        return R.ok(freeFlowApplicationService.getFreeFlowApplyList(userId, page, size));
    }

    @GetMapping("/detail")
    @Operation(summary = "自由流程详情")
    public R<Map<String, Object>> detail(@RequestParam String instId) {
        return R.ok(freeFlowApplicationService.getFreeFlowDetail(instId));
    }

    @PostMapping("/cancel")
    @Operation(summary = "取消自由流程")
    public R<Void> cancel(@RequestBody Map<String, Object> params) {
        String instId = params.get("instId") == null ? null : String.valueOf(params.get("instId"));
        String reason = params.get("reason") == null ? null : String.valueOf(params.get("reason"));
        freeFlowApplicationService.cancelFreeFlow(instId, reason);
        return R.ok("success");
    }
}
