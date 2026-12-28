package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ImAiWorkspaceActionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * IM AI 工作台 API（待办落库/转日程、未读与我未回复聚合、FAQ/知识库推荐、摘要、托管规则、审计）。
 * 20261227-chenweihua：
 * 1) 路径与 ImAiNativeGovernanceController 同前缀 /im/ai-native，便于前端统一出口；
 * 2) Controller 只做参数透传，权限/租户/审计/规则全部下沉到 Service；
 * 3) 全部接口沿用 portal:layout:query 业务入口权限，不新增越权面。
 * 20261228（IM-AI-NATIVE-4.0）：改为只依赖 {@link ImAiWorkspaceActionPort}，
 * 传统 REST 与 /action/invoke 同源经 Action Gateway 闸门（Schema/Policy/风险/HITL/幂等/Outbox/审计）。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/im/ai-native")
public class ImAiWorkspaceController {

    private final ImAiWorkspaceActionPort workspaceActionPort;

    // ---------------------------- 待办落库 / 转日程 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/persist")
    public R<Map<String, Object>> todoPersist(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.todoPersist(body));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/todos/persisted")
    public R<Map<String, Object>> todoList(@RequestParam(required = false) String sessionId,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) Integer limit) {
        return R.ok(workspaceActionPort.todoList(sessionId, status, limit));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/complete")
    public R<Map<String, Object>> todoComplete(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.todoComplete(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/remove")
    public R<Map<String, Object>> todoRemove(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.todoRemove(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/to-schedule")
    public R<Map<String, Object>> todoToSchedule(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.todoSchedule(body));
    }

    // ---------------------------- 未读与我未回复聚合 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/unread/aggregate")
    public R<Map<String, Object>> unreadAggregate(@RequestParam(required = false) Integer limit) {
        return R.ok(workspaceActionPort.unreadAggregate(limit));
    }

    // ---------------------------- 未读 / 定时摘要 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/digest")
    public R<Map<String, Object>> digest(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return R.ok(workspaceActionPort.digestGenerate(boolOrNull(b.get("useModel")), integerOrNull(b.get("limit"))));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/digest/sub")
    public R<Map<String, Object>> digestSubGet() {
        return R.ok(workspaceActionPort.digestSubGet());
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/digest/sub/save")
    public R<Map<String, Object>> digestSubSave(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.digestSubSave(body));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/digest/history")
    public R<Map<String, Object>> digestHistory(@RequestParam(required = false) Integer limit) {
        return R.ok(workspaceActionPort.digestHistory(limit));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/digest/check")
    public R<Map<String, Object>> digestCheck() {
        return R.ok(workspaceActionPort.digestCheck());
    }

    // ---------------------------- 托管规则引擎 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/takeover/rules")
    public R<Map<String, Object>> ruleList() {
        return R.ok(workspaceActionPort.ruleList());
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/takeover/rules/save")
    public R<Map<String, Object>> ruleSave(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.ruleSave(body));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/takeover/rules/delete")
    public R<Map<String, Object>> ruleDelete(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.ruleDelete(lng(body.get("id"))));
    }

    // ---------------------------- AI 审计 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/audit/list")
    public R<Map<String, Object>> auditList(@RequestParam(required = false) Integer limit) {
        return R.ok(workspaceActionPort.auditList(limit));
    }

    // ---------------------------- FAQ / 知识库推荐回复 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/faq/list")
    public R<Map<String, Object>> faqList(@RequestParam(required = false) String keyword) {
        return R.ok(workspaceActionPort.faqList(keyword));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/save")
    public R<Map<String, Object>> faqSave(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.faqSave(body));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/delete")
    public R<Map<String, Object>> faqDelete(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.faqDelete(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/hit")
    public R<Map<String, Object>> faqHit(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.faqHit(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/ai-draft")
    public R<Map<String, Object>> faqAiDraft(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceActionPort.faqDraft(str(body.get("question")), str(body.get("context"))));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/recommend-reply")
    public R<Map<String, Object>> recommendReply(@RequestParam(required = false) String sessionId,
                                                 @RequestParam(defaultValue = "friend") String sessionType,
                                                 @RequestParam(required = false) String query,
                                                 @RequestParam(required = false) Integer limit) {
        return R.ok(workspaceActionPort.recommendReply(sessionId, sessionType, query, limit));
    }

    private static Long lng(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Integer integerOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            String text = String.valueOf(value).trim();
            return text.isEmpty() ? null : Integer.valueOf(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Boolean boolOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String text = String.valueOf(value).trim().toLowerCase();
        if ("true".equals(text) || "1".equals(text)) {
            return Boolean.TRUE;
        }
        if ("false".equals(text) || "0".equals(text)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
