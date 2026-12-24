package org.flowengine.workai.api.controller;

import java.util.List;
import java.util.Map;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.api.support.AiSseSupport;
import org.flowengine.workai.api.support.WaStreamExecutor;
import org.flowengine.workai.application.service.AiChatAppService;
import org.flowengine.workai.application.service.AiOpenAppService;
import org.flowengine.workai.application.support.AiContext;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import cn.dev33.satoken.annotation.SaCheckLogin;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/** 员工侧 AI 助手：可见智能体、会话、流式对话（支持嵌入令牌）、消息反馈。 */
@RestController
@RequestMapping("/workai/assistant")
@RequiredArgsConstructor
public class AiAssistantController {

    private final AiChatAppService chatService;
    private final AiOpenAppService openService;
    private final WaStreamExecutor streamExecutor;

    @SaCheckLogin
    @GetMapping("/agents")
    public R<List<Map<String, Object>>> agents() {
        return R.ok(chatService.listAgentsForUser(AiContexts.current()));
    }

    @SaCheckLogin
    @GetMapping("/conversations")
    public R<List<Map<String, Object>>> conversations() {
        return R.ok(chatService.conversations(AiContexts.current()));
    }

    @SaCheckLogin
    @PostMapping("/conversations")
    public R<Map<String, Object>> createConversation(@RequestBody(required = false) Map<String, Object> body) {
        return R.ok(chatService.createConversation(AiContexts.current(), body == null ? Map.of() : body));
    }

    @SaCheckLogin
    @PutMapping("/conversations/{id}")
    public R<Map<String, Object>> updateConversation(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(chatService.updateConversation(AiContexts.current(), id, body));
    }

    @SaCheckLogin
    @DeleteMapping("/conversations/{id}")
    public R<Void> deleteConversation(@PathVariable Long id) {
        chatService.deleteConversation(AiContexts.current(), id);
        return R.ok();
    }

    @SaCheckLogin
    @GetMapping("/conversations/{id}/messages")
    public R<List<Map<String, Object>>> messages(@PathVariable Long id) {
        return R.ok(chatService.messages(AiContexts.current(), id));
    }

    /** 流式对话：登录态或 X-AI-Embed-Token 嵌入令牌二选一 */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody Map<String, Object> body,
                                 @RequestHeader(value = "X-AI-Embed-Token", required = false) String embedToken,
                                 HttpServletResponse response) {
        AiContext ctx;
        if (embedToken != null && !embedToken.isBlank()) {
            ctx = openService.verifyEmbedToken(embedToken);
        } else if (AiContexts.isLoggedIn()) {
            ctx = AiContexts.current();
        } else {
            throw new ServiceException("[AI_OPEN_005] 请先登录或提供有效的嵌入令牌");
        }
        return AiSseSupport.start(response, streamExecutor, AiSseSupport.DEFAULT_TIMEOUT_MS,
                sink -> chatService.chat(ctx, body, sink));
    }

    @SaCheckLogin
    @PostMapping("/messages/{id}/feedback")
    public R<Void> feedback(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        chatService.feedback(AiContexts.current(), id, body);
        return R.ok();
    }
}