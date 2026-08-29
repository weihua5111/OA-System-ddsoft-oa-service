package org.flowengine.application.im.web;

import cn.dev33.satoken.stp.StpLogic;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImTransportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 20250515-陈伟华-IM 传输层 Controller（SSE + Long-Polling + Polling）
 * <p>
 * 功能说明：
 * 1. SSE 长连接：/fe/im/transport/sse/connect
 * 2. Long-Polling：/fe/im/transport/long-poll
 * 3. 普通轮询：/fe/im/transport/poll
 * 4. 统计信息：/fe/im/transport/stats
 * <p>
 * 对齐前端 useImWebSocket.ts 的多策略降级：
 * - WebSocket 失败 → SSE
 * - SSE 失败 → Long-Polling
 * - Long-Polling 失败 → Polling
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM传输层接口", description = "SSE/Long-Polling/Polling 降级通道")
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/transport")
public class ImTransportController {

    private final ImSseService sseService;
    private final ImTransportService transportService;
    private final ImSecurityUtil securityUtil;

    @Autowired(required = false)
    private StpLogic stpLogic;

    /**
     * 手动验证登录（兼容前端从 query 参数传入 token）
     *
     * 20260526-陈伟华-修复：SSE 连接失败 "未登录或token无效"
     * 原因：Sa-Token 的 getLoginIdByToken() 在 token 作为 URL 参数传递时，
     *       Session 中没有完整的 LoginUser 信息，导致返回 null
     * 解决：token 验证成功后，从 Redis (satoken:session:{token}) 读取 LoginUser 获取 userId
     */
    private Long getLoginUserId(String tokenParam) {
        // 1. 尝试从 securityUtil 获取当前登录用户（Cookie/Session 方式）
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId != null) {
                return userId;
            }
        } catch (Exception ignored) {}

        // 2. 尝试从 token 参数解析
        if (tokenParam != null && !tokenParam.isBlank()) {
            try {
                // 2.1 验证 Token 有效性（Sa-Token 存储验证）
                if (stpLogic != null) {
                    Object loginId = stpLogic.getLoginIdByToken(tokenParam);
                    if (loginId != null) {
                        // loginId 可能是 token 的 key，不是真实的 userId
                        // 2.2 从 Redis 获取完整的 LoginUser（与登录时存入的 key 一致）
                        return resolveUserIdByToken(tokenParam);
                    }
                }
            } catch (Exception e) {
                log.debug("[IM-Transport] 从token参数解析失败: {}", e.getMessage());
            }
        }

        return null;
    }

    /**
     * 通过 Token 从 Redis 获取 userId
     * 与 LoginHelper.login() 中存入 Redis 的 key 一致
     *
     * 20260526-陈伟华-新增：解决 Token 验证后无法获取用户信息的问题
     */
    private Long resolveUserIdByToken(String token) {
        try {
            Object user = RedisUtils.getCacheObject("satoken:session:" + token);
            if (user instanceof org.flowengine.common.core.domain.model.LoginUser loginUser) {
                return loginUser.getUserId();
            }
            // Fallback: 尝试解析 loginId
            if (user != null) {
                return Long.parseLong(String.valueOf(user));
            }
        } catch (Exception e) {
            log.warn("[IM-Transport] 从Redis获取LoginUser失败: {}", e.getMessage());
        }
        return null;
    }

    // ========== SSE 端点 ==========

    /**
     * SSE 连接端点
     * 前端调用：EventSource('/fe/im/transport/sse/connect?token=xxx')
     *
     * 20260526-陈伟华-修复：SSE 连接失败时返回错误 Emitter 而不是抛出异常，
     *       避免触发 GlobalExceptionHandler 导致 HttpMediaTypeNotAcceptableException
     */
    @GetMapping(value = "/sse/connect", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "SSE连接", description = "建立SSE长连接，服务端主动推送消息")
    public SseEmitter sseConnect(
            @Parameter(description = "用户ID（可选，默认当前登录用户）") @RequestParam(required = false) String userId,
            @Parameter(description = "Token") @RequestParam(required = false) String token) {
        try {
            // 手动验证登录
            Long loginUserId = getLoginUserId(token);
            if (loginUserId == null) {
                log.warn("[SSE] 未能获取有效登录用户");
                return createErrorEmitter("NOT_LOGIN");
            }

            // 获取当前用户ID
            String currentUserId = userId;
            if (currentUserId == null || currentUserId.isBlank()) {
                currentUserId = String.valueOf(loginUserId);
            }

            log.info("[SSE] 用户{}请求建立SSE连接", currentUserId);
            return sseService.createConnection(currentUserId, token);
        } catch (Exception e) {
            log.error("[SSE] 建立连接失败: {}", e.getMessage());
            return createErrorEmitter("CONNECT_FAILED");
        }
    }

    /**
     * 创建错误 SSE Emitter
     * 返回错误信息后自动关闭连接，让前端 EventSource 触发 onerror 并自动重试
     *
     * 20260526-陈伟华-新增：解决 SSE 接口异常时 GlobalExceptionHandler 无法返回 JSON 的问题
     * 修复：不再抛出异常，避免触发 GlobalExceptionHandler
     */
    private SseEmitter createErrorEmitter(String errorCode) {
        SseEmitter emitter = new SseEmitter(3000L); // 3秒后自动关闭
        try {
            emitter.send(SseEmitter.event()
                .name("error")
                .data("{\"code\":\"" + errorCode + "\"}"));
        } catch (Exception e) {
            log.debug("[SSE] 错误事件发送失败", e);
        } finally {
            emitter.complete();
        }
        return emitter;
    }

    /**
     * SSE 统计信息
     */
    @GetMapping("/sse/stats")
    @Operation(summary = "SSE统计", description = "获取SSE连接统计信息")
    public R<Map<String, Object>> sseStats(@Parameter(description = "Token") @RequestParam(required = false) String token) {
        if (getLoginUserId(token) == null) {
            return R.fail("未登录或token无效");
        }
        return R.ok(sseService.getStats());
    }

    /**
     * 强制断开SSE连接（管理员）
     */
    @PostMapping("/sse/disconnect")
    @Operation(summary = "断开SSE", description = "强制断开指定用户的SSE连接")
    public R<Void> sseDisconnect(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "Token") @RequestParam(required = false) String token) {
        if (getLoginUserId(token) == null) {
            return R.fail("未登录或token无效");
        }
        try {
            sseService.disconnectUser(userId);
            return R.ok();
        } catch (Exception e) {
            log.error("[SSE] 断开连接失败: {}", e.getMessage());
            return R.fail("断开连接失败");
        }
    }

    // ========== Long-Polling 端点 ==========

    /**
     * Long-Polling 端点
     * 前端调用：fetch('/fe/im/transport/long-poll?lastMessageId=xxx&token=xxx')
     * - 有消息：立即返回
     * - 无消息：等待最多30秒，有新消息到达时立即返回
     */
    @GetMapping("/long-poll")
    @Operation(summary = "长轮询", description = "长轮询获取消息，最多等待30秒")
    public R<List<Map<String, Object>>> longPoll(
            @Parameter(description = "最后消息ID（用于增量拉取）") @RequestParam(required = false) String lastMessageId,
            @Parameter(description = "用户ID（可选）") @RequestParam(required = false) String userId,
            @Parameter(description = "Token") @RequestParam(required = false) String token) {
        try {
            // 手动验证登录
            Long loginUserId = getLoginUserId(token);
            if (loginUserId == null) {
                return R.fail("未登录或token无效");
            }

            // 获取当前用户ID
            String currentUserId = userId;
            if (currentUserId == null || currentUserId.isBlank()) {
                currentUserId = String.valueOf(loginUserId);
            }

            log.debug("[Long-Poll] 用户{}请求长轮询, lastMessageId={}", currentUserId, lastMessageId);
            List<Map<String, Object>> messages = transportService.longPoll(currentUserId, lastMessageId);
            log.debug("[Long-Poll] 返回{}条消息给用户{}", messages.size(), currentUserId);
            return R.ok(messages);
        } catch (Exception e) {
            log.error("[Long-Poll] 长轮询失败: {}", e.getMessage());
            return R.fail("长轮询失败: " + e.getMessage());
        }
    }

    // ========== 普通轮询端点 ==========

    /**
     * 普通轮询端点
     * 前端调用：fetch('/fe/im/transport/poll?lastMessageId=xxx&token=xxx')
     * 立即返回当前待处理消息，不等待
     */
    @GetMapping("/poll")
    @Operation(summary = "普通轮询", description = "立即返回当前待处理消息，不等待")
    public R<List<Map<String, Object>>> poll(
            @Parameter(description = "最后消息ID（用于增量拉取）") @RequestParam(required = false) String lastMessageId,
            @Parameter(description = "用户ID（可选）") @RequestParam(required = false) String userId,
            @Parameter(description = "Token") @RequestParam(required = false) String token) {
        try {
            // 手动验证登录
            Long loginUserId = getLoginUserId(token);
            if (loginUserId == null) {
                return R.fail("未登录或token无效");
            }

            // 获取当前用户ID
            String currentUserId = userId;
            if (currentUserId == null || currentUserId.isBlank()) {
                currentUserId = String.valueOf(loginUserId);
            }

            log.debug("[Poll] 用户{}请求轮询, lastMessageId={}", currentUserId, lastMessageId);
            List<Map<String, Object>> messages = transportService.poll(currentUserId, lastMessageId);
            log.debug("[Poll] 返回{}条消息给用户{}", messages.size(), currentUserId);
            return R.ok(messages);
        } catch (Exception e) {
            log.error("[Poll] 轮询失败: {}", e.getMessage());
            return R.fail("轮询失败: " + e.getMessage());
        }
    }

    // ========== 统计与管理 ==========

    /**
     * 获取传输层统计信息
     */
    @GetMapping("/stats")
    @Operation(summary = "传输层统计", description = "获取SSE/Long-Polling/Polling统计信息")
    public R<Map<String, Object>> getStats(@Parameter(description = "Token") @RequestParam(required = false) String token) {
        if (getLoginUserId(token) == null) {
            return R.fail("未登录或token无效");
        }
        Map<String, Object> sseStats = sseService.getStats();
        Map<String, Object> transportStats = transportService.getStats();

        return R.ok(Map.of(
                "sse", sseStats,
                "transport", transportStats,
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 检查用户是否有待处理消息
     */
    @GetMapping("/has-pending")
    @Operation(summary = "检查待处理消息", description = "检查当前用户是否有待处理消息")
    public R<Map<String, Object>> hasPendingMessages(
            @Parameter(description = "用户ID（可选）") @RequestParam(required = false) String userId,
            @Parameter(description = "Token") @RequestParam(required = false) String token) {
        try {
            // 手动验证登录
            Long loginUserId = getLoginUserId(token);
            if (loginUserId == null) {
                return R.fail("未登录或token无效");
            }

            String currentUserId = userId;
            if (currentUserId == null || currentUserId.isBlank()) {
                currentUserId = String.valueOf(loginUserId);
            }

            boolean hasPending = transportService.hasUnreadPollMessages(currentUserId);
            int pendingCount = transportService.getUserPendingCount(currentUserId);

            return R.ok(Map.of(
                    "hasPending", hasPending,
                    "pendingCount", pendingCount
            ));
        } catch (Exception e) {
            log.error("[Transport] 检查待处理消息失败: {}", e.getMessage());
            return R.fail("检查失败");
        }
    }

    /**
     * 清空用户待处理消息（管理员）
     */
    @PostMapping("/clear-pending")
    @Operation(summary = "清空待处理消息", description = "清空指定用户的待处理消息队列")
    public R<Void> clearPendingMessages(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "Token") @RequestParam(required = false) String token) {
        if (getLoginUserId(token) == null) {
            return R.fail("未登录或token无效");
        }
        try {
            transportService.clearUserMessages(userId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Transport] 清空待处理消息失败: {}", e.getMessage());
            return R.fail("清空失败");
        }
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    @Operation(summary = "健康检查", description = "检查传输层服务是否正常")
    public R<Map<String, Object>> health() {
        return R.ok(Map.of(
                "status", "UP",
                "sse", sseService.getStats(),
                "transport", transportService.getStats(),
                "timestamp", System.currentTimeMillis()
        ));
    }
}
