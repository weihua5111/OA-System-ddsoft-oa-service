package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * STUDIO-AI-10 Studio AI 多轮编辑会话接口：
 * <ul>
 *   <li>{@code GET /studio/ai/sessions}：会话列表（按 projectId/pageId/status 过滤；非管理员仅本人会话）；</li>
 *   <li>{@code GET /studio/ai/sessions/{sessionId}}：会话详情（含选区/最近补丁/历史轮次）；</li>
 *   <li>{@code POST /studio/ai/sessions/{sessionId}/reset}：重置会话上下文（L2 写 Action，需人工确认）。</li>
 * </ul>
 * 鉴权/租户/幂等/HITL/审计沿用既有 {@code StudioAiController}/{@code StudioAiGenerationController} 口径：
 * 全部经 {@link StudioWriteActionPort} 走 Action 网关（契约/Policy/幂等/审计/Outbox），入口层只做参数解析与投影。
 * 20261227-chenweihua STUDIO-AI-10
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/ai/sessions")
@SaCheckLogin
public class StudioAiSessionController {

    private static final String ACTION_LIST = "studio.ai.session.list";
    private static final String ACTION_DETAIL = "studio.ai.session.detail";
    private static final String ACTION_RESET = "studio.ai.session.reset";

    private final StudioWriteActionPort studioWriteActionPort;

    @GetMapping
    public R<List<Map<String, Object>>> sessions(@RequestParam(required = false) String projectId,
                                                 @RequestParam(required = false) String pageId,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false, defaultValue = "20") int limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId",
                StudioRestActionSupport.text(parseOptionalLong(projectId, "projectId")));
        StudioRestActionSupport.putIfNotNull(args, "pageId",
                StudioRestActionSupport.text(parseOptionalLong(pageId, "pageId")));
        if (status != null && !status.isBlank()) {
            args.put("status", status.trim().toUpperCase(Locale.ROOT));
        }
        args.put("limit", Math.max(1, Math.min(limit <= 0 ? 20 : limit, 50)));
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_LIST, args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.mapList(StudioRestActionSupport.result(outcome).get("items")));
    }

    @GetMapping("/{sessionId}")
    public R<Map<String, Object>> sessionDetail(@PathVariable String sessionId) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("sessionId", sessionId);
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_DETAIL, args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.result(outcome));
    }

    @PostMapping("/{sessionId}/reset")
    public R<Map<String, Object>> reset(@PathVariable String sessionId) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("sessionId", sessionId);
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_RESET, args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        Map<String, Object> result = StudioRestActionSupport.result(outcome);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sessionId", result.getOrDefault("sessionId", sessionId));
        data.put("reset", result.getOrDefault("reset", true));
        data.put("status", result.get("status"));
        return R.ok(data);
    }

    private static Long parseOptionalLong(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(field + " 格式不正确");
        }
    }
}
