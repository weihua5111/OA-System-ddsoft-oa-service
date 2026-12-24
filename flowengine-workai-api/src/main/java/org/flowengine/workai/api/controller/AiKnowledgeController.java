package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiKnowledgeAppService;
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

/** 知识库：库管理、文档入库（文本/文件/URL）、检索测试。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/knowledge")
@RequiredArgsConstructor
public class AiKnowledgeController {

    private final AiKnowledgeAppService service;

    @SaCheckPermission("ai:knowledge:list")
    @GetMapping("/kbs")
    public R<List<Map<String, Object>>> listKbs() {
        return R.ok(service.listKbs(AiContexts.current()));
    }

    @SaCheckPermission("ai:knowledge:add")
    @PostMapping("/kbs")
    public R<Map<String, Object>> addKb(@RequestBody Map<String, Object> body) {
        return R.ok(service.saveKb(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:knowledge:edit")
    @PutMapping("/kbs/{id}")
    public R<Map<String, Object>> editKb(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.saveKb(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:knowledge:remove")
    @DeleteMapping("/kbs/{id}")
    public R<Void> removeKb(@PathVariable Long id) {
        service.deleteKb(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:knowledge:list")
    @GetMapping("/kbs/{kbId}/docs")
    public R<List<Map<String, Object>>> docs(@PathVariable Long kbId) {
        return R.ok(service.docs(AiContexts.current(), kbId));
    }

    @SaCheckPermission("ai:knowledge:upload")
    @PostMapping("/docs")
    public R<Map<String, Object>> uploadDoc(@RequestBody Map<String, Object> body) {
        return R.ok(service.uploadDoc(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:knowledge:remove")
    @DeleteMapping("/docs/{id}")
    public R<Void> removeDoc(@PathVariable Long id) {
        service.deleteDoc(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:knowledge:execute")
    @PostMapping("/retrieve")
    public R<List<Map<String, Object>>> retrieve(@RequestBody Map<String, Object> body) {
        return R.ok(service.retrieveTest(AiContexts.current(), body));
    }
}