package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.impl.ImAiReplyRecommendService;
import org.flowengine.system.service.impl.ImAiWorkspaceService;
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
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/im/ai-native")
public class ImAiWorkspaceController {

    private final ImAiWorkspaceService workspaceService;
    private final ImAiReplyRecommendService recommendService;

    // ---------------------------- 待办落库 / 转日程 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/persist")
    public R<Map<String, Object>> todoPersist(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.todoPersist(body));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/todos/persisted")
    public R<Map<String, Object>> todoList(@RequestParam(required = false) String sessionId,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) Integer limit) {
        return R.ok(workspaceService.todoList(sessionId, status, limit));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/complete")
    public R<Map<String, Object>> todoComplete(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.todoComplete(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/remove")
    public R<Map<String, Object>> todoRemove(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.todoRemove(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/todos/to-schedule")
    public R<Map<String, Object>> todoToSchedule(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.todoToSchedule(body));
    }

    // ---------------------------- 未读与我未回复聚合 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/unread/aggregate")
    public R<Map<String, Object>> unreadAggregate(@RequestParam(required = false) Integer limit) {
        return R.ok(workspaceService.unreadAggregate(limit));
    }

    // ---------------------------- 未读 / 定时摘要 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/digest")
    public R<Map<String, Object>> digest(@RequestBody(required = false) Map<String, Object> body) {
        return R.ok(workspaceService.digest(body == null ? Map.of() : body));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/digest/sub")
    public R<Map<String, Object>> digestSubGet() {
        return R.ok(workspaceService.digestSubGet());
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/digest/sub/save")
    public R<Map<String, Object>> digestSubSave(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.digestSubSave(body));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/digest/history")
    public R<Map<String, Object>> digestHistory(@RequestParam(required = false) Integer limit) {
        return R.ok(workspaceService.digestHistory(limit));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/digest/check")
    public R<Map<String, Object>> digestCheck() {
        return R.ok(workspaceService.digestCheck());
    }

    // ---------------------------- 托管规则引擎 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/takeover/rules")
    public R<Map<String, Object>> ruleList() {
        return R.ok(workspaceService.ruleList());
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/takeover/rules/save")
    public R<Map<String, Object>> ruleSave(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.ruleSave(body));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/takeover/rules/delete")
    public R<Map<String, Object>> ruleDelete(@RequestBody Map<String, Object> body) {
        return R.ok(workspaceService.ruleDelete(lng(body.get("id"))));
    }

    // ---------------------------- AI 审计 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/audit/list")
    public R<Map<String, Object>> auditList(@RequestParam(required = false) Integer limit) {
        return R.ok(workspaceService.auditList(limit));
    }

    // ---------------------------- FAQ / 知识库推荐回复 ----------------------------

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/faq/list")
    public R<Map<String, Object>> faqList(@RequestParam(required = false) String keyword) {
        return R.ok(recommendService.faqList(keyword));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/save")
    public R<Map<String, Object>> faqSave(@RequestBody Map<String, Object> body) {
        return R.ok(recommendService.faqSave(body));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/delete")
    public R<Map<String, Object>> faqDelete(@RequestBody Map<String, Object> body) {
        return R.ok(recommendService.faqDelete(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/hit")
    public R<Map<String, Object>> faqHit(@RequestBody Map<String, Object> body) {
        return R.ok(recommendService.faqHit(lng(body.get("id"))));
    }

    @SaCheckPermission("portal:layout:query")
    @PostMapping("/faq/ai-draft")
    public R<Map<String, Object>> faqAiDraft(@RequestBody Map<String, Object> body) {
        return R.ok(recommendService.faqAiDraft(body));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/recommend-reply")
    public R<Map<String, Object>> recommendReply(@RequestParam(required = false) String sessionId,
                                                 @RequestParam(defaultValue = "friend") String sessionType,
                                                 @RequestParam(required = false) String query,
                                                 @RequestParam(required = false) Integer limit) {
        return R.ok(recommendService.recommendReply(sessionId, sessionType, query, limit));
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
}
