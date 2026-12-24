package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiPromptAppService;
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

/** 提示词库：模板 CRUD。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/prompt")
@RequiredArgsConstructor
public class AiPromptController {

    private final AiPromptAppService service;

    @SaCheckPermission("ai:prompt:list")
    @GetMapping
    public R<List<Map<String, Object>>> list() {
        return R.ok(service.list(AiContexts.current()));
    }

    @SaCheckPermission("ai:prompt:add")
    @PostMapping
    public R<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:prompt:edit")
    @PutMapping("/{id}")
    public R<Map<String, Object>> edit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:prompt:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        service.delete(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:prompt:edit")
    @PostMapping("/{id}/publish")
    public R<Map<String, Object>> publish(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        String note = body == null ? "" : String.valueOf(body.getOrDefault("changeNote", ""));
        return R.ok(service.publish(AiContexts.current(), id, note));
    }

    @SaCheckPermission("ai:prompt:list")
    @GetMapping("/{id}/versions")
    public R<List<Map<String, Object>>> versions(@PathVariable Long id) {
        return R.ok(service.versions(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:prompt:edit")
    @PostMapping("/{id}/versions/{versionNo}/rollback")
    public R<Map<String, Object>> rollback(@PathVariable Long id, @PathVariable int versionNo) {
        return R.ok(service.rollback(AiContexts.current(), id, versionNo));
    }
}