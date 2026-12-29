package org.flowengine.workai.api.controller;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiApprovalAppService;
import org.flowengine.workai.application.service.AiOpsAppService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;

/** 运营与审计：审批、运行记录、审计日志（CSV 导出）、概览统计、用量与高频问题。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin")
@RequiredArgsConstructor
public class AiOpsController {

    private final AiApprovalAppService approvalService;
    private final AiOpsAppService opsService;

    // ---- 审批 ----
    @SaCheckPermission("ai:approval:list")
    @GetMapping("/approvals")
    public R<Map<String, Object>> approvals(@RequestParam(required = false) Long userId,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String toolCode,
                                            @RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(approvalService.page(AiContexts.current(), userId, status, toolCode, pageNum, pageSize));
    }

    @SaCheckPermission("ai:approval:approve")
    @PostMapping("/approvals/{id}/approve")
    public R<Map<String, Object>> approve(@PathVariable Long id) {
        return R.ok(approvalService.approve(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:approval:reject")
    @PostMapping("/approvals/{id}/reject")
    public R<Map<String, Object>> reject(@PathVariable Long id,
                                         @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null ? "" : String.valueOf(body.getOrDefault("reason", ""));
        return R.ok(approvalService.reject(AiContexts.current(), id, reason));
    }

    @SaCheckPermission("ai:approval:approve")
    @PostMapping("/approvals/{id}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable Long id) {
        return R.ok(approvalService.cancel(AiContexts.current(), id));
    }

    // ---- 运行记录 ----
    @SaCheckPermission("ai:run:list")
    @GetMapping("/runs")
    public R<Map<String, Object>> runs(@RequestParam(required = false) Long userId,
                                       @RequestParam(required = false) Long agentId,
                                       @RequestParam(required = false) Long workflowId,
                                       @RequestParam(required = false) Long automationId,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String triggerType,
                                       @RequestParam(required = false) String from,
                                       @RequestParam(required = false) String to,
                                       @RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "20") int pageSize) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("userId", userId);
        f.put("agentId", agentId);
        // 20261230-chenweihua：支持按工作流 / 自动化任务维度审计使用明细
        f.put("workflowId", workflowId);
        f.put("automationId", automationId);
        f.put("status", status);
        f.put("triggerType", triggerType);
        f.put("from", from);
        f.put("to", to);
        return R.ok(opsService.runs(AiContexts.current(), f, pageNum, pageSize));
    }

    @SaCheckPermission("ai:run:list")
    @GetMapping("/runs/{id}")
    public R<Map<String, Object>> runDetail(@PathVariable Long id) {
        return R.ok(opsService.runDetail(AiContexts.current(), id));
    }

    // ---- 审计 ----
    @SaCheckPermission("ai:audit:list")
    @GetMapping("/audits")
    public R<Map<String, Object>> audits(@RequestParam(required = false) Long userId,
                                         @RequestParam(required = false) String toolCode,
                                         @RequestParam(required = false) String success,
                                         @RequestParam(required = false) String from,
                                         @RequestParam(required = false) String to,
                                         @RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(opsService.audits(AiContexts.current(), auditFilters(userId, toolCode, success, from, to),
                pageNum, pageSize));
    }

    @SaCheckPermission("ai:audit:export")
    @GetMapping("/audits/export")
    public ResponseEntity<byte[]> exportAudits(@RequestParam(required = false) Long userId,
                                               @RequestParam(required = false) String toolCode,
                                               @RequestParam(required = false) String success,
                                               @RequestParam(required = false) String from,
                                               @RequestParam(required = false) String to) {
        String csv = opsService.auditExportCsv(AiContexts.current(), auditFilters(userId, toolCode, success, from, to));
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"ai-audit-logs.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(bytes);
    }

    private static Map<String, Object> auditFilters(Long userId, String toolCode, String success, String from,
                                                    String to) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("userId", userId);
        f.put("toolCode", toolCode);
        if (success != null && !success.isBlank()) {
            f.put("success", success);
        }
        f.put("from", from);
        f.put("to", to);
        return f;
    }

    // ---- 概览与用量 ----
    @SaCheckPermission("ai:overview:list")
    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        return R.ok(opsService.dashboard(AiContexts.current()));
    }

    @SaCheckPermission("ai:overview:list")
    @GetMapping("/usage")
    public R<Map<String, Object>> usage(@RequestParam(required = false) String from,
                                        @RequestParam(required = false) String to) {
        return R.ok(opsService.usage(AiContexts.current(), from, to));
    }

    @SaCheckPermission("ai:overview:list")
    @GetMapping("/usage/export")
    public ResponseEntity<byte[]> exportUsage(@RequestParam(required = false) String from,
                                              @RequestParam(required = false) String to) {
        String csv = opsService.usageExportCsv(AiContexts.current(), from, to);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"ai-usage.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @SaCheckPermission("ai:overview:list")
    @GetMapping("/hotpaths")
    public R<List<Map<String, Object>>> hotPaths(@RequestParam(defaultValue = "7") int days,
                                                 @RequestParam(defaultValue = "10") int limit) {
        return R.ok(opsService.hotPaths(AiContexts.current(), days, limit));
    }
}