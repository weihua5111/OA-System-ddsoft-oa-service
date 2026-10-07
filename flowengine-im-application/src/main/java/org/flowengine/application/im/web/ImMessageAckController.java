package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImAckParticipantGuard;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260908-新增：消息回执确认控制器
 * <p>
 * 20260911-修复：强制登录；回执 userId 必须与当前登录用户一致，禁止伪造送达状态。
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/ack")
@RequiredArgsConstructor
public class ImMessageAckController {

    private final ImMessageReliabilityService reliabilityService;
    private final ImSecurityUtil securityUtil;

    @SaCheckLogin
    @PostMapping
    public R<Map<String, Object>> acknowledgeMessage(
            @RequestParam String messageId,
            @RequestParam(required = false) String userId) {

        String currentUserId = securityUtil.getCurrentUserIdString();
        String actor = ImAckParticipantGuard.resolveActorOrNull(currentUserId, userId);
        if (actor == null) {
            if (currentUserId == null || currentUserId.isBlank()) {
                return R.ok(Map.of("success", false, "error", "未登录"));
            }
            log.warn("[Ack] 拒绝伪造回执: loginUser={}, claimedUser={}, messageId={}",
                    currentUserId, userId, messageId);
            return R.ok(Map.of("success", false, "error", "无权为其他用户确认回执"));
        }

        log.info("[Ack] 收到消息回执: messageId={}, userId={}", messageId, actor);

        try {
            reliabilityService.handleAck(messageId, actor);
            return R.ok(Map.of(
                    "success", true,
                    "messageId", messageId,
                    "userId", actor,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (Exception e) {
            log.error("[Ack] 处理回执失败: messageId={}, userId={}, error={}",
                    messageId, actor, e.getMessage());
            return R.ok(Map.of(
                    "success", false,
                    "error", e.getMessage() != null ? e.getMessage() : "ack failed",
                    "messageId", messageId,
                    "userId", actor
            ));
        }
    }

    @SaCheckLogin
    @GetMapping("/status")
    public R<Map<String, Object>> getMessageStatus(@RequestParam String messageId) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("error", "未登录", "messageId", messageId));
        }
        try {
            return R.ok(reliabilityService.getMessageStatus(messageId, currentUserId));
        } catch (Exception e) {
            log.error("[Ack] 查询消息状态失败: messageId={}, error={}", messageId, e.getMessage());
            return R.ok(Map.of("error", e.getMessage() != null ? e.getMessage() : "query failed", "messageId", messageId));
        }
    }

    @SaCheckLogin
    @GetMapping("/status/batch")
    public R<Map<String, Object>> getBatchMessageStatus(@RequestParam String messageIds) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("success", false, "error", "未登录"));
        }
        try {
            // 必须先 trim 再交给批量方法：Redis key 是按原始字符串拼的，
            // 带前导空格的 id 会查不中，而下面用 trim 后的 id 回查就拿到 null，
            // 塞进 Map.of 会抛 NPE 让整个接口失败。逗号后带空格是最常见的调用格式。
            List<String> ids = new ArrayList<>();
            for (String raw : messageIds.split(",")) {
                String trimmed = raw.trim();
                if (!trimmed.isEmpty()) {
                    ids.add(trimmed);
                }
            }
            if (ids.isEmpty()) {
                return R.ok(Map.of("success", true, "results", Map.of(),
                        "timestamp", System.currentTimeMillis()));
            }
            // 一次 MGET 取回全部消息状态，取代逐条 GET；归属校验仍在服务内逐条做
            Map<String, Map<String, Object>> batch = reliabilityService.getMessageStatusBatch(ids, currentUserId);
            Map<String, Object> results = new HashMap<>();
            for (String id : ids) {
                // getOrDefault 兜底：批量结果理论上覆盖全部入参，但万一将来某条被跳过，
                // 也不要把 null 塞进 Map.of 抛 NPE，而是回一个明确的错误对象
                results.put(id, batch.getOrDefault(id, Map.of("error", "Message not found", "messageId", id)));
            }
            return R.ok(Map.of(
                    "success", true,
                    "results", results,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (Exception e) {
            log.error("[Ack] 批量查询消息状态失败: messageIds={}, error={}", messageIds, e.getMessage());
            return R.ok(Map.of(
                    "success", false,
                    "error", e.getMessage() != null ? e.getMessage() : "batch query failed"
            ));
        }
    }
}
