package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiEvalAppService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;

/** 评测：用例 CRUD、单条/批量执行与结果查询。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/eval")
@RequiredArgsConstructor
public class AiEvalController {

    private final AiEvalAppService service;

    @SaCheckPermission("ai:eval:list")
    @GetMapping("/cases")
    public R<List<Map<String, Object>>> cases(@RequestParam(required = false) Long agentId) {
        return R.ok(service.cases(AiContexts.current(), agentId));
    }

    @SaCheckPermission("ai:eval:add")
    @PostMapping("/cases")
    public R<Map<String, Object>> addCase(@RequestBody Map<String, Object> body) {
        return R.ok(service.saveCase(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:eval:edit")
    @PutMapping("/cases/{id}")
    public R<Map<String, Object>> editCase(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.saveCase(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:eval:remove")
    @DeleteMapping("/cases/{id}")
    public R<Void> removeCase(@PathVariable Long id) {
        service.deleteCase(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:eval:execute")
    @PostMapping("/cases/{id}/run")
    public R<Map<String, Object>> runCase(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, Object> body) {
        Long versionId = body == null ? null : org.flowengine.workai.application.support.AiJson.longVal(body, "versionId");
        return R.ok(service.runCase(AiContexts.current(), id, versionId));
    }

    @SaCheckPermission("ai:eval:list")
    @GetMapping("/feedback-candidates")
    public R<List<Map<String, Object>>> feedbackCandidates(@RequestParam(required = false) Long agentId) {
        return R.ok(service.feedbackCandidates(AiContexts.current(), agentId));
    }

    @SaCheckPermission("ai:eval:add")
    @PostMapping("/feedback-candidates/convert")
    public R<Map<String, Object>> convertFeedback(@RequestBody Map<String, Object> body) {
        return R.ok(service.convertFeedback(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:eval:execute")
    @PostMapping("/run-all")
    public R<Map<String, Object>> runAll(@RequestBody(required = false) Map<String, Object> body) {
        Long agentId = body == null ? null : org.flowengine.workai.application.support.AiJson.longVal(body, "agentId");
        Long versionId = body == null ? null : org.flowengine.workai.application.support.AiJson.longVal(body, "versionId");
        return R.ok(service.runAll(AiContexts.current(), agentId, versionId));
    }

    @SaCheckPermission("ai:eval:list")
    @GetMapping("/runs")
    public R<List<Map<String, Object>>> runs(@RequestParam(required = false) Long caseId) {
        return R.ok(service.runs(AiContexts.current(), caseId));
    }

    @SaCheckPermission("ai:eval:list")
    @GetMapping("/batches")
    public R<List<Map<String, Object>>> batches(@RequestParam(required = false) Long agentId) {
        return R.ok(service.batches(AiContexts.current(), agentId));
    }

    @SaCheckPermission("ai:eval:list")
    @GetMapping("/compare")
    public R<Map<String, Object>> compare(@RequestParam(required = false) Long agentId,
                                          @RequestParam String batchA, @RequestParam String batchB) {
        return R.ok(service.compare(AiContexts.current(), agentId, batchA, batchB));
    }
}
