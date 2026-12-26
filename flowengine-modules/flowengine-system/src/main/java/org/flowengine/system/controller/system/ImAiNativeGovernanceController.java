package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ImAiNativeActionPort;
import org.flowengine.system.service.impl.ImAiNativeActionService;
import org.flowengine.system.service.impl.ImAutonomousAgentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * IM AI 原生投影 API（D2-06-02 / D2-06-03）。
 * 依赖：ImAiNativeActionPort。
 * 被依赖：/wecom 聊天页 AI 助手条。
 * 约束：与 /action/invoke 共用同一端口；Controller 不承载业务规则。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/im/ai-native")
public class ImAiNativeGovernanceController {

    private final ImAiNativeActionPort port;
    private final ImAiNativeActionService aiService;
    private final ImAutonomousAgentService agentService;

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/governance")
    public R<Map<String, Object>> governance() {
        return R.ok(aiService.governance());
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/shadow-compare")
    public R<Map<String, Object>> shadowCompare(@RequestBody Map<String, Object> body) {
        return R.ok(aiService.shadowCompare(str(body.get("sessionId")), str(body.get("content")),
                str(body.get("requestKey"))));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/context")
    public R<Map<String, Object>> context(@RequestParam String sessionId,
                                          @RequestParam(defaultValue = "friend") String sessionType,
                                          @RequestParam(required = false) Integer limit) {
        return R.ok(port.context(sessionId, sessionType, limit));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/summary")
    public R<Map<String, Object>> summary(@RequestParam String sessionId,
                                          @RequestParam(defaultValue = "friend") String sessionType,
                                          @RequestParam(required = false) Integer limit) {
        return R.ok(port.summary(sessionId, sessionType, limit));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/todos")
    public R<Map<String, Object>> todos(@RequestParam String sessionId,
                                        @RequestParam(defaultValue = "friend") String sessionType,
                                        @RequestParam(required = false) Integer limit) {
        return R.ok(port.todos(sessionId, sessionType, limit));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/sensitive-check")
    public R<Map<String, Object>> sensitiveCheck(@RequestBody Map<String, Object> body) {
        return R.ok(port.checkSensitive(str(body.get("content"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/draft")
    public R<Map<String, Object>> draft(@RequestBody Map<String, Object> body) {
        return R.ok(port.draft(str(body.get("sessionId")), str(body.get("content")), str(body.get("requestKey"))));
    }

    /** 20261226-chenweihua：真实大模型自主规划入口，输出可核验的规划轨迹与人工确认用草稿。 */
    @SaCheckPermission("portal:layout:query")
    @PostMapping("/agent/run")
    public R<Map<String, Object>> agentRun(@RequestBody Map<String, Object> body) {
        return R.ok(agentService.run(body));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
