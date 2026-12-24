package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiAutomationAppService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;

/** 自动化：定时/一次性/Webhook 触发配置与立即执行。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/automation")
@RequiredArgsConstructor
public class AiAutomationController {

    private final AiAutomationAppService service;

    @SaCheckPermission("ai:automation:list")
    @GetMapping
    public R<List<Map<String, Object>>> list() {
        return R.ok(service.list(AiContexts.current()));
    }

    @SaCheckPermission("ai:automation:list")
    @GetMapping("/archived")
    public R<List<Map<String, Object>>> archived() {
        return R.ok(service.listArchived(AiContexts.current()));
    }

    @SaCheckPermission("ai:automation:edit")
    @PostMapping("/{id}/archive")
    public R<Map<String, Object>> archive(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, Object> body) {
        boolean archived = body == null || Boolean.TRUE.equals(body.get("archived"))
                || "true".equalsIgnoreCase(String.valueOf(body.getOrDefault("archived", "true")));
        return R.ok(service.archive(AiContexts.current(), id, archived));
    }

    @SaCheckPermission("ai:automation:add")
    @PostMapping
    public R<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:automation:edit")
    @PutMapping("/{id}")
    public R<Map<String, Object>> edit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:automation:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        service.delete(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:automation:execute")
    @PostMapping("/{id}/run-now")
    public R<Map<String, Object>> runNow(@PathVariable Long id) {
        return R.ok(service.runNow(AiContexts.current(), id));
    }
}