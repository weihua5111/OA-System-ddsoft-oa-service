package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMessageQueueService;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * IM消息队列控制器
 * <p>
 * 高性能版队列接口 (/fe/im/queue/*)
 * 用于消息队列管理和状态监控：
 * - /fe/im/queue/send           - 发送消息到队列
 * - /fe/im/queue/push          - 推送消息到用户
 * - /fe/im/queue/offline        - 存储离线消息
 * - /fe/im/queue/status        - 获取队列状态
 * - /fe/im/queue/stats         - 获取队列统计
 *
 */
@Slf4j
@Tag(name = "IM消息队列接口", description = "消息队列管理和状态监控")
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：flowengine-server/src/main/resources/application.yml → flowengine.im.stream-enabled
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/queue")
public class ImQueueController {

    private final ImMessageQueueService messageQueueService;
    private final ImSecurityPort securityUtil;

    /**
     * 发送消息到队列（异步）
     */
    @SaCheckLogin
    @PostMapping("/send")
    @Operation(summary = "发送消息到队列", description = "将消息发送到Redis Stream队列异步处理")
    public R<Void> sendToQueue(
            @Parameter(description = "目标用户ID") @RequestParam String toUserId,
            @Parameter(description = "消息内容") @RequestParam String content,
            @Parameter(description = "消息类型 single/group") @RequestParam(required = false, defaultValue = "single") String type) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            messageQueueService.sendMessageToQueue(
                String.valueOf(userId), toUserId, content);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Queue] 发送消息到队列失败: {}", e.getMessage());
            return R.fail("发送失败");
        }
    }

    /**
     * 推送消息到用户
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @SaCheckLogin
    @PostMapping("/push")
    @Operation(summary = "推送消息到用户", description = "通过队列将消息推送给指定用户")
    public R<Void> pushToUser(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "消息ID") @RequestParam String msgId,
            @Parameter(description = "消息内容") @RequestParam String content) {
        try {
            messageQueueService.pushMessageToQueue(userId, msgId, content);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Queue] 推送消息失败: {}", e.getMessage());
            return R.fail("推送失败");
        }
    }

    /**
     * 存储离线消息
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @SaCheckLogin
    @PostMapping("/offline")
    @Operation(summary = "存储离线消息", description = "将消息存储为离线消息，用户下次登录时推送")
    public R<Void> storeOffline(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "消息ID") @RequestParam String msgId,
            @Parameter(description = "消息内容") @RequestParam String content,
            @Parameter(description = "TTL（秒）") @RequestParam(required = false, defaultValue = "604800") Long ttl) {
        try {
            messageQueueService.storeOfflineMessage(userId, msgId, content, ttl);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Queue] 存储离线消息失败: {}", e.getMessage());
            return R.fail("存储失败");
        }
    }

    /**
     * 批量推送消息
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @SaCheckLogin
    @PostMapping("/batchPush")
    @Operation(summary = "批量推送消息", description = "将消息批量推送给多个用户")
    public R<Void> batchPush(
            @Parameter(description = "用户ID列表") @RequestBody List<String> userIds,
            @Parameter(description = "消息ID") @RequestParam String msgId,
            @Parameter(description = "消息内容") @RequestParam String content) {
        try {
            messageQueueService.pushBatchMessagesToQueue(userIds, msgId, content);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Queue] 批量推送失败: {}", e.getMessage());
            return R.fail("批量推送失败");
        }
    }

    /**
     * 获取队列状态
     */
    @SaCheckLogin
    @GetMapping("/status")
    @Operation(summary = "获取队列状态", description = "获取各消息队列的当前状态")
    public R<Map<String, Object>> getQueueStatus() {
        try {
            return R.ok(messageQueueService.getQueueStatus());
        } catch (Exception e) {
            log.error("[Queue] 获取队列状态失败: {}", e.getMessage());
            return R.fail("获取状态失败");
        }
    }

    /**
     * 获取队列长度
     */
    @SaCheckLogin
    @GetMapping("/length")
    @Operation(summary = "获取队列长度", description = "获取指定队列类型的消息数量")
    public R<Long> getQueueLength(
            @Parameter(description = "队列类型: send/push/offline/dlq") @RequestParam String queueType) {
        try {
            long length = messageQueueService.getQueueLength(queueType);
            return R.ok(length);
        } catch (Exception e) {
            log.error("[Queue] 获取队列长度失败: {}", e.getMessage());
            return R.fail("获取长度失败");
        }
    }

    /**
     * 清理队列
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @SaCheckLogin
    @DeleteMapping("/trim")
    @Operation(summary = "清理队列", description = "清理过期的消息，保留最近的maxLen条")
    public R<Void> trimQueue(
            @Parameter(description = "保留消息数量") @RequestParam(defaultValue = "10000") Long maxLen) {
        try {
            messageQueueService.trimQueues(maxLen);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Queue] 清理队列失败: {}", e.getMessage());
            return R.fail("清理失败");
        }
    }
}
