package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiCapabilityAppService;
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

/** 能力与调用权限：工具目录（启停/审批模式/试调用）与 ACL 规则。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin")
@RequiredArgsConstructor
public class AiCapabilityController {

    private final AiCapabilityAppService service;

    @SaCheckPermission("ai:capability:list")
    @GetMapping("/capability")
    public R<List<Map<String, Object>>> list() {
        return R.ok(service.list(AiContexts.current()));
    }

    @SaCheckPermission("ai:capability:edit")
    @PutMapping("/capability")
    public R<Map<String, Object>> updateSetting(@RequestBody Map<String, Object> body) {
        return R.ok(service.updateSetting(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:capability:execute")
    @PostMapping("/capability/test")
    public R<Map<String, Object>> testInvoke(@RequestBody Map<String, Object> body) {
        return R.ok(service.testInvoke(AiContexts.current(), body));
    }

    // ---- ACL ----
    @SaCheckPermission("ai:acl:list")
    @GetMapping("/acl")
    public R<List<Map<String, Object>>> aclRules() {
        return R.ok(service.aclRules(AiContexts.current()));
    }

    @SaCheckPermission("ai:acl:list")
    @GetMapping("/acl/subjects")
    public R<List<Map<String, Object>>> aclSubjects(@RequestParam String type) {
        return R.ok(service.subjectOptions(AiContexts.current(), type));
    }

    @SaCheckPermission("ai:acl:add")
    @PostMapping("/acl")
    public R<Map<String, Object>> addAcl(@RequestBody Map<String, Object> body) {
        return R.ok(service.saveAcl(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:acl:list")
    @PostMapping("/acl/check")
    public R<Map<String, Object>> checkAcl(@RequestBody Map<String, Object> body) {
        return R.ok(service.checkAcl(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:acl:edit")
    @PutMapping("/acl/{id}")
    public R<Map<String, Object>> editAcl(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.saveAcl(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:acl:remove")
    @DeleteMapping("/acl/{id}")
    public R<Void> removeAcl(@PathVariable Long id) {
        service.deleteAcl(AiContexts.current(), id);
        return R.ok();
    }
}