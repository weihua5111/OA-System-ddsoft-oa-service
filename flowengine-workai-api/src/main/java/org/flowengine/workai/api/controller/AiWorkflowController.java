package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiWorkflowAppService;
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

/** 工作流：节点式编排 CRUD、发布版本、测试运行、高频问题生成草稿。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/workflow")
@RequiredArgsConstructor
public class AiWorkflowController {

    private final AiWorkflowAppService service;

    @SaCheckPermission("ai:workflow:list")
    @GetMapping
    public R<List<Map<String, Object>>> list() {
        return R.ok(service.list(AiContexts.current()));
    }

    @SaCheckPermission("ai:workflow:list")
    @GetMapping("/{id}")
    public R<Map<String, Object>> get(@PathVariable Long id) {
        return R.ok(service.get(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:workflow:add")
    @PostMapping
    public R<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:workflow:edit")
    @PutMapping("/{id}")
    public R<Map<String, Object>> edit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:workflow:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        service.delete(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:workflow:publish")
    @PostMapping("/{id}/publish")
    public R<Map<String, Object>> publish(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, Object> body) {
        String note = body == null ? null : String.valueOf(body.getOrDefault("note", ""));
        return R.ok(service.publish(AiContexts.current(), id, note));
    }

    @SaCheckPermission("ai:workflow:list")
    @GetMapping("/{id}/versions")
    public R<List<Map<String, Object>>> versions(@PathVariable Long id) {
        return R.ok(service.versions(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:workflow:publish")
    @PostMapping("/{id}/versions/{versionId}/rollback")
    public R<Map<String, Object>> rollbackVersion(@PathVariable Long id, @PathVariable Long versionId) {
        return R.ok(service.rollbackVersion(AiContexts.current(), id, versionId));
    }

    @SaCheckPermission("ai:workflow:execute")
    @PostMapping("/{id}/test-run")
    public R<Map<String, Object>> testRun(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.testRun(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:workflow:add")
    @PostMapping("/hotpaths/draft")
    public R<Map<String, Object>> createFromHot(@RequestBody Map<String, Object> body) {
        return R.ok(service.createFromHot(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:workflow:publish")
    @PostMapping("/hotpaths/crystallize")
    public R<Map<String, Object>> crystallizeFromHot(@RequestBody Map<String, Object> body) {
        return R.ok(service.crystallizeFromHot(AiContexts.current(), body));
    }
}