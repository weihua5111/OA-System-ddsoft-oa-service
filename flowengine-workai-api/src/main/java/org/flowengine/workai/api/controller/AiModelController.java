package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.api.support.AiSseSupport;
import org.flowengine.workai.api.support.WaStreamExecutor;
import org.flowengine.workai.application.service.AiModelAppService;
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

/** 模型服务管理：厂商账号、模型实例、连通性测试、调试台流式试聊。 */
@SaCheckLogin
@RestController
@RequestMapping("/workai/admin/model")
@RequiredArgsConstructor
public class AiModelController {

    private final AiModelAppService service;
    private final WaStreamExecutor streamExecutor;

    @SaCheckPermission("ai:provider:list")
    @GetMapping("/protocols")
    public R<List<Map<String, Object>>> protocols() {
        return R.ok(service.supportedProtocols());
    }

    @SaCheckPermission("ai:provider:list")
    @GetMapping("/providers")
    public R<List<Map<String, Object>>> providers() {
        return R.ok(service.providers(AiContexts.current()));
    }

    @SaCheckPermission("ai:provider:add")
    @PostMapping("/providers")
    public R<Map<String, Object>> addProvider(@RequestBody Map<String, Object> body) {
        return R.ok(service.saveProvider(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:provider:edit")
    @PutMapping("/providers/{id}")
    public R<Map<String, Object>> editProvider(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.saveProvider(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:provider:remove")
    @DeleteMapping("/providers/{id}")
    public R<Void> removeProvider(@PathVariable Long id) {
        service.deleteProvider(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:provider:execute")
    @PostMapping("/providers/{id}/test")
    public R<Map<String, Object>> testProvider(@PathVariable Long id,
                                               @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(service.testProvider(AiContexts.current(), id, body == null ? Map.of() : body));
    }

    @SaCheckPermission("ai:model:list")
    @GetMapping("/models")
    public R<List<Map<String, Object>>> models(@RequestParam(required = false) Long providerId,
                                               @RequestParam(required = false) String modelType) {
        return R.ok(service.models(AiContexts.current(), providerId, modelType));
    }

    @SaCheckPermission("ai:model:add")
    @PostMapping("/models")
    public R<Map<String, Object>> addModel(@RequestBody Map<String, Object> body) {
        return R.ok(service.saveModel(AiContexts.current(), null, body));
    }

    @SaCheckPermission("ai:model:edit")
    @PutMapping("/models/{id}")
    public R<Map<String, Object>> editModel(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(service.saveModel(AiContexts.current(), id, body));
    }

    @SaCheckPermission("ai:model:remove")
    @DeleteMapping("/models/{id}")
    public R<Void> removeModel(@PathVariable Long id) {
        service.deleteModel(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckPermission("ai:model:execute")
    @PostMapping("/models/{id}/test")
    public R<Map<String, Object>> testModel(@PathVariable Long id) {
        return R.ok(service.testModel(AiContexts.current(), id));
    }

    @SaCheckPermission("ai:model:execute")
    @PostMapping(value = "/playground", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter playground(@RequestBody Map<String, Object> body, HttpServletResponse response) {
        var ctx = AiContexts.current();
        return AiSseSupport.start(response, streamExecutor, AiSseSupport.DEFAULT_TIMEOUT_MS,
                sink -> service.playground(ctx, body, sink));
    }
}