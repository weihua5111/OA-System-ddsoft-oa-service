package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.api.support.AiSseSupport;
import org.flowengine.workai.api.support.WaStreamExecutor;
import org.flowengine.workai.application.service.AiAgentAppService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/** 智能体管理：草稿配置、发布/下线/回滚、版本列表、调试流式对话。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/agent")
@RequiredArgsConstructor
public class AiAgentController {

    private final AiAgentAppService service;
    private final WaStreamExecutor streamExecutor;

    @SaCheckPermission("ai:agent:list")
    @GetMapping
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String keyword) {
        return R.ok(service.list(AiContexts.current(), keyword));
    }

    @SaCheckPermission("ai:agent:list")
    @GetMapping("/{id}")
    public R<Map<String, Object>> get(@PathVariable Long id) {
        return R.ok(service.get(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:agent:add")
    @PostMapping
    public R<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:agent:edit")
    @PutMapping("/{id}")
    public R<Map<String, Object>> edit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.save(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:agent:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        service.delete(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:agent:publish")
    @PostMapping("/{id}/publish")
    public R<Map<String, Object>> publish(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, Object> body) {
        String note = body == null ? null : String.valueOf(body.getOrDefault("note", ""));
        return R.ok(service.publish(AiContexts.current(), id, note));
    }

    @SaCheckPermission("ai:agent:publish")
    @PostMapping("/{id}/offline")
    public R<Map<String, Object>> offline(@PathVariable Long id) {
        return R.ok(service.offline(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:agent:publish")
    @PostMapping("/{id}/rollback")
    public R<Map<String, Object>> rollback(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long versionId = org.flowengine.workai.application.support.AiJson.longVal(body, "versionId");
        if (versionId == null) {
            return R.fail("请选择要回滚的版本");
        }
        return R.ok(service.rollback(AiContexts.current(), id, versionId));
    }

    @SaCheckPermission("ai:agent:list")
    @GetMapping("/{id}/versions")
    public R<List<Map<String, Object>>> versions(@PathVariable Long id) {
        return R.ok(service.versions(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:agent:execute")
    @PostMapping(value = "/{id}/debug", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter debug(@PathVariable Long id, @RequestBody Map<String, Object> body,
                            HttpServletResponse response) {
        var ctx = AiContexts.current();
        return AiSseSupport.start(response, streamExecutor, AiSseSupport.DEFAULT_TIMEOUT_MS,
                sink -> service.debug(ctx, id, body, sink));
    }
}