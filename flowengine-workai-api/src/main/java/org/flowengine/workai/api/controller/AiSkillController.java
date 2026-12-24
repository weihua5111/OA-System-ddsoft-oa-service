package org.flowengine.workai.api.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiSkillAppService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/** 技能中心：SKILL.md 上传解析、编辑、发布、删除。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/skill")
@RequiredArgsConstructor
public class AiSkillController {

    private final AiSkillAppService service;

    @SaCheckPermission("ai:skill:list")
    @GetMapping
    public R<List<Map<String, Object>>> list() {
        return R.ok(service.skills(AiContexts.current()));
    }

    @SaCheckPermission("ai:skill:add")
    @PostMapping
    public R<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        return R.ok(service.saveSkill(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:skill:edit")
    @PutMapping("/{id}")
    public R<Map<String, Object>> edit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.saveSkill(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:skill:add")
    @PostMapping("/upload")
    public R<Map<String, Object>> upload(@RequestBody Map<String, Object> body) {
        return R.ok(service.uploadSkill(AiContexts.current(), body));
    }

    @SaCheckPermission("ai:skill:publish")
    @PostMapping("/{id}/publish")
    public R<Map<String, Object>> publish(@PathVariable Long id) {
        return R.ok(service.publishSkill(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:skill:edit")
    @PostMapping("/{id}/submit")
    public R<Map<String, Object>> submit(@PathVariable Long id) {
        return R.ok(service.submitSkill(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:skill:publish")
    @PostMapping("/{id}/review")
    public R<Map<String, Object>> review(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.reviewSkill(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:skill:list")
    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        Map<String, Object> file = service.exportSkill(AiContexts.current(), id);
        byte[] bytes = String.valueOf(file.get("content")).getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "markdown", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(String.valueOf(file.get("fileName")), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @SaCheckPermission("ai:skill:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        service.deleteSkill(AiContexts.current(), id);
        return R.ok();
    }
}