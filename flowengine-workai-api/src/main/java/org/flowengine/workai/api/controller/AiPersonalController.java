package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiApprovalAppService;
import org.flowengine.workai.application.service.AiOpenAppService;
import org.flowengine.workai.application.service.AiOpsAppService;
import org.flowengine.workai.application.service.AiSkillAppService;
import org.flowengine.workai.application.support.AiJson;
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

/** 个人空间：我的审批、我的记忆、我的用量、嵌入令牌签发。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/my")
@RequiredArgsConstructor
public class AiPersonalController {

    private final AiApprovalAppService approvalService;
    private final AiSkillAppService skillService;
    private final AiOpsAppService opsService;
    private final AiOpenAppService openService;

    @GetMapping("/approvals")
    public R<Map<String, Object>> approvals(@RequestParam(required = false) String status) {
        return R.ok(approvalService.mine(AiContexts.current(), status));
    }

    @PostMapping("/approvals/{id}/approve")
    public R<Map<String, Object>> approve(@PathVariable Long id) {
        return R.ok(approvalService.approvePersonal(AiContexts.current(), id));
    }

    @PostMapping("/approvals/{id}/reject")
    public R<Map<String, Object>> reject(@PathVariable Long id,
                                         @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null ? "" : String.valueOf(body.getOrDefault("reason", ""));
        return R.ok(approvalService.rejectPersonal(AiContexts.current(), id, reason));
    }

    @PostMapping("/approvals/{id}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable Long id) {
        return R.ok(approvalService.cancel(AiContexts.current(), id));
    }

    @GetMapping("/usage")
    public R<Map<String, Object>> usage(@RequestParam(defaultValue = "30") int days) {
        return R.ok(opsService.myUsage(AiContexts.current(), days));
    }

    @SaCheckPermission("ai:memory:list")
    @GetMapping("/memories")
    public R<List<Map<String, Object>>> memories() {
        return R.ok(skillService.memories(AiContexts.current()));
    }

    @SaCheckPermission("ai:memory:add")
    @PostMapping("/memories")
    public R<Map<String, Object>> addMemory(@RequestBody Map<String, Object> body) {
        return R.ok(skillService.addMemory(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:memory:add")
    @PutMapping("/memories/{id}")
    public R<Map<String, Object>> toggleMemory(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(skillService.toggleMemory(AiContexts.current(), id, AiJson.boolVal(body, "enabled", true)));
    }

    @SaCheckPermission("ai:memory:remove")
    @DeleteMapping("/memories/{id}")
    public R<Void> deleteMemory(@PathVariable Long id) {
        skillService.deleteMemory(AiContexts.current(), id);
        return R.ok();
    }

    @PostMapping("/embed-token")
    public R<Map<String, Object>> embedToken() {
        return R.ok(openService.issueEmbedToken(AiContexts.current()));
    }
}