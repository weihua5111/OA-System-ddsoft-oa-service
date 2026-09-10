package org.flowengine.application.im.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 20260908-新增：消息回执确认控制器
 * <p>
 * 功能说明：
 * 1. 接收客户端的消息送达回执
 * 2. 更新消息状态为已确认
 * 3. 触发后续业务逻辑
 * <p>
 * 回执接口：
 * - POST /fe/im/ack: 客户端确认消息送达
 * - GET /fe/im/ack/status: 查询消息状态
 *
 * @author AI-FlowEngine, 2026-09-08
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/ack")
@RequiredArgsConstructor
public class ImMessageAckController {

    private final ImMessageReliabilityService reliabilityService;

    /**
     * 接收消息回执确认
     *
     * @param messageId 消息ID
     * @param userId 用户ID
     * @return 确认结果
     */
    @PostMapping
    public Map<String, Object> acknowledgeMessage(
            @RequestParam String messageId,
            @RequestParam String userId) {

        log.info("[Ack] 收到消息回执: messageId={}, userId={}", messageId, userId);

        try {
            reliabilityService.handleAck(messageId, userId);

            return Map.of(
                    "success", true,
                    "messageId", messageId,
                    "userId", userId,
                    "timestamp", System.currentTimeMillis()
            );
        } catch (Exception e) {
            log.error("[Ack] 处理回执失败: messageId={}, userId={}, error={}",
                    messageId, userId, e.getMessage());
            return Map.of(
                    "success", false,
                    "error", e.getMessage(),
                    "messageId", messageId,
                    "userId", userId
            );
        }
    }

    /**
     * 查询消息状态
     *
     * @param messageId 消息ID
     * @return 消息状态
     */
    @GetMapping("/status")
    public Map<String, Object> getMessageStatus(@RequestParam String messageId) {
        log.debug("[Ack] 查询消息状态: messageId={}", messageId);

        try {
            Map<String, Object> status = reliabilityService.getMessageStatus(messageId);
            return status;
        } catch (Exception e) {
            log.error("[Ack] 查询消息状态失败: messageId={}, error={}", messageId, e.getMessage());
            return Map.of(
                    "error", e.getMessage(),
                    "messageId", messageId
            );
        }
    }

    /**
     * 批量查询消息状态
     *
     * @param messageIds 消息ID列表（逗号分隔）
     * @return 消息状态列表
     */
    @GetMapping("/status/batch")
    public Map<String, Object> getBatchMessageStatus(@RequestParam String messageIds) {
        log.debug("[Ack] 批量查询消息状态: messageIds={}", messageIds);

        try {
            String[] ids = messageIds.split(",");
            Map<String, Object> results = new java.util.HashMap<>();

            for (String id : ids) {
                results.put(id, reliabilityService.getMessageStatus(id.trim()));
            }

            return Map.of(
                    "success", true,
                    "results", results,
                    "timestamp", System.currentTimeMillis()
            );
        } catch (Exception e) {
            log.error("[Ack] 批量查询消息状态失败: messageIds={}, error={}", messageIds, e.getMessage());
            return Map.of(
                    "success", false,
                    "error", e.getMessage()
            );
        }
    }
}