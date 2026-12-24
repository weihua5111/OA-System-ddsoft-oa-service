package org.flowengine.workai.api.controller;

import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiAutomationAppService;
import org.flowengine.workai.application.service.AiOpenAppService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;

/** 开放能力：MCP JSON-RPC 端点与自动化 Webhook 触发端点。 */
@RestController
@RequestMapping("/workai")
@RequiredArgsConstructor
public class AiOpenController {

    private final AiOpenAppService openService;
    private final AiAutomationAppService automationService;

    @SaCheckLogin
    @PostMapping("/mcp")
    public Map<String, Object> mcp(@RequestBody Map<String, Object> body) {
        return openService.mcp(AiContexts.current(), body);
    }

    /** 页面嵌入助手换取当前员工短期令牌（默认 1 小时），前端仅放内存、不落 localStorage */
    @SaCheckLogin
    @PostMapping("/embed/token")
    public R<Map<String, Object>> embedToken() {
        return R.ok(openService.issueEmbedToken(AiContexts.current()));
    }

    @SaIgnore
    @PostMapping("/hooks/{key}")
    public R<Map<String, Object>> hook(@PathVariable String key,
                                       @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(automationService.webhook(key, body == null ? Map.of() : body));
    }
}