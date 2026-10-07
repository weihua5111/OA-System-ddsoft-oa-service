package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImTypingService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * IM 正在输入状态控制器
 * <p>
 * 处理typing事件的HTTP接口（备用WebSocket失败时使用）
 *
 * @author chenweihua
 * @since 2026-09-12
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/typing")
@RequiredArgsConstructor
public class ImTypingController {

    private final ImTypingService typingService;
    private final ImSecurityUtil securityUtil;

    @SaCheckLogin
    @PostMapping("/start")
    public R<Map<String, Object>> startTyping(
            @RequestParam String toUserId,
            @RequestParam(defaultValue = "friend") String sessionType) {

        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("success", false, "error", "未登录"));
        }

        log.info("[Typing] 开始输入: from={}, to={}, type={}", currentUserId, toUserId, sessionType);

        try {
            typingService.startTyping(currentUserId, toUserId, sessionType);
            return R.ok(Map.of(
                    "success", true,
                    "fromUserId", currentUserId,
                    "toUserId", toUserId,
                    "sessionType", sessionType,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (Exception e) {
            log.error("[Typing] 开始输入失败: from={}, to={}, type={}, error={}",
                    currentUserId, toUserId, sessionType, e.getMessage());
            return R.ok(Map.of(
                    "success", false,
                    "error", e.getMessage() != null ? e.getMessage() : "start typing failed"
            ));
        }
    }

    @SaCheckLogin
    @PostMapping("/stop")
    public R<Map<String, Object>> stopTyping(
            @RequestParam String toUserId,
            @RequestParam(defaultValue = "friend") String sessionType) {

        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("success", false, "error", "未登录"));
        }

        log.info("[Typing] 停止输入: from={}, to={}, type={}", currentUserId, toUserId, sessionType);

        try {
            typingService.stopTyping(currentUserId, toUserId, sessionType);
            return R.ok(Map.of(
                    "success", true,
                    "fromUserId", currentUserId,
                    "toUserId", toUserId,
                    "sessionType", sessionType,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (Exception e) {
            log.error("[Typing] 停止输入失败: from={}, to={}, type={}, error={}",
                    currentUserId, toUserId, sessionType, e.getMessage());
            return R.ok(Map.of(
                    "success", false,
                    "error", e.getMessage() != null ? e.getMessage() : "stop typing failed"
            ));
        }
    }

    @SaCheckLogin
    @GetMapping("/query")
    public R<Map<String, Object>> queryTypingUsers(
            @RequestParam String sessionId,
            @RequestParam(defaultValue = "friend") String sessionType) {

        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("error", "未登录", "sessionId", sessionId));
        }

        try {
            var typingUsers = typingService.getTypingUsers(currentUserId, sessionId, sessionType);
            return R.ok(Map.of(
                    "success", true,
                    "sessionId", sessionId,
                    "sessionType", sessionType,
                    "typingUsers", typingUsers,
                    "count", typingUsers.size(),
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (Exception e) {
            log.error("[Typing] 查询正在输入用户失败: sessionId={}, type={}, error={}",
                    sessionId, sessionType, e.getMessage());
            return R.ok(Map.of(
                    "error", e.getMessage() != null ? e.getMessage() : "query failed",
                    "sessionId", sessionId
            ));
        }
    }
}
