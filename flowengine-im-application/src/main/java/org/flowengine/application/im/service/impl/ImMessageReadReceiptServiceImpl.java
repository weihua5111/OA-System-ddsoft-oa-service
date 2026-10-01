package org.flowengine.application.im.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageReadReceiptDTO;
import org.flowengine.application.im.service.ImMessageReadReceiptService;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * P0-1: 消息已读回执服务实现
 * <p>
 * 负责处理消息已读回执功能，包括已读状态更新、已读用户统计、已读时间记录等
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageReadReceiptServiceImpl implements ImMessageReadReceiptService {

    private final ImMessageRepository messageRepository;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ImRealtimePushService realtimePushService;

    /**
     * 已读标记的Redis key前缀
     */
    private static final String READ_MARK_KEY_PREFIX = "im:read:mark:";

    /**
     * 已读标记的Redis锁过期时间（秒）
     */
    private static final long READ_MARK_LOCK_EXPIRE_SECONDS = 5;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markAsRead(MessageReadReceiptDTO readReceiptDTO) {
        if (readReceiptDTO == null || readReceiptDTO.msgId() == null || readReceiptDTO.userId() == null) {
            log.warn("[MessageReadReceipt] 已读回执参数不完整: msgId={}, userId={}", 
                    readReceiptDTO != null ? readReceiptDTO.msgId() : null, 
                    readReceiptDTO != null ? readReceiptDTO.userId() : null);
            return false;
        }

        String msgId = readReceiptDTO.msgId();
        Long userId = readReceiptDTO.userId();
        // G1-4 修复：锁粒度从 msgId:userId 提升为消息级。
        // 原实现每人一把锁，群聊多人同时已读同一消息时读改写互相覆盖、readCount 偏小；
        // 消息级锁保证同一消息的已读集合串行合并。推送移至锁外，避免网络 IO 拉长持锁时间。
        String lockKey = READ_MARK_KEY_PREFIX + msgId;

        String fromUserId = null;
        int readCount = 0;
        boolean updated = false;
        try {
            Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(
                lockKey, 
                "1", 
                READ_MARK_LOCK_EXPIRE_SECONDS, 
                TimeUnit.SECONDS
            );

            if (locked == null || !locked) {
                log.debug("[MessageReadReceipt] 消息已被其他已读线程处理，跳过（分布式锁）: msgId={}, userId={}", msgId, userId);
                return true;
            }

            try {
                // 检查是否已读（二次检查）
                if (isReadByUser(msgId, userId)) {
                    log.debug("[MessageReadReceipt] 用户已读消息，跳过: msgId={}, userId={}", msgId, userId);
                    return true;
                }

                // 查询消息
                Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
                if (messageOpt.isEmpty()) {
                    log.warn("[MessageReadReceipt] 消息不存在: msgId={}", msgId);
                    return false;
                }

                ImMessage message = messageOpt.get();

                // 解析已读用户ID列表，添加异常处理
                List<Long> readUserIds;
                try {
                    readUserIds = parseReadUserIds(message.getReadUserIds());
                } catch (Exception e) {
                    log.error("[MessageReadReceipt] 解析已读用户ID列表失败，使用空列表: msgId={}, error={}", msgId, e.getMessage());
                    readUserIds = new ArrayList<>();
                }
                
                // 添加新的已读用户（防止重复）
                if (!readUserIds.contains(userId)) {
                    readUserIds.add(userId);
                }

                // 更新已读统计
                message.setReadUserIds(formatReadUserIds(readUserIds));
                message.setReadCount(readUserIds.size());
                message.setLastReadTime(LocalDateTime.now());

                // 保存更新
                messageRepository.update(message);

                fromUserId = message.getFromUserId();
                readCount = readUserIds.size();
                updated = true;

                log.debug("[MessageReadReceipt] 消息已读标记成功: msgId={}, userId={}, readCount={}", 
                        msgId, userId, readCount);
                return true;
            } finally {
                // 释放分布式锁
                try {
                    stringRedisTemplate.delete(lockKey);
                } catch (Exception e) {
                    log.error("[MessageReadReceipt] 释放已读锁失败: msgId={}, userId={}, error={}", msgId, userId, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("[MessageReadReceipt] 消息已读标记失败: msgId={}, userId={}, error={}", 
                    msgId, userId, e.getMessage(), e);
            return false;
        } finally {
            // 锁外推送已读通知，避免网络 IO 拖长持锁时间
            if (updated) {
                pushReadNotification(msgId, userId, fromUserId, readCount);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchMarkAsRead(List<MessageReadReceiptDTO> readReceiptDTOList) {
        if (readReceiptDTOList == null || readReceiptDTOList.isEmpty()) {
            return 0;
        }

        try {
            // 分组处理：按消息ID分组，减少数据库查询次数
            Map<String, List<MessageReadReceiptDTO>> msgIdGroup = readReceiptDTOList.stream()
                .collect(Collectors.groupingBy(MessageReadReceiptDTO::msgId));

            int totalSuccessCount = 0;

            for (Map.Entry<String, List<MessageReadReceiptDTO>> entry : msgIdGroup.entrySet()) {
                String msgId = entry.getKey();
                List<MessageReadReceiptDTO> dtos = entry.getValue();

                // G1-4 修复：批量已读同样按消息级加锁，
                // 避免同一消息的多个已读请求（含并发群聊已读）读改写互相覆盖。
                String lockKey = READ_MARK_KEY_PREFIX + msgId;
                try {
                    Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(
                        lockKey,
                        "1",
                        READ_MARK_LOCK_EXPIRE_SECONDS,
                        TimeUnit.SECONDS
                    );
                    if (locked == null || !locked) {
                        log.debug("[MessageReadReceipt] 批量标记已读时消息被其他线程处理，跳过: msgId={}", msgId);
                        continue;
                    }
                } catch (Exception e) {
                    log.warn("[MessageReadReceipt] 批量标记已读获取锁失败，降级继续: msgId={}, error={}", msgId, e.getMessage());
                    // 降级：不阻塞批量流程，继续执行（无锁时最坏情况是并发覆盖，已由异常日志暴露）
                }

                try {
                    // 查询消息一次
                    Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
                    if (messageOpt.isEmpty()) {
                        log.warn("[MessageReadReceipt] 批量标记已读时消息不存在: msgId={}", msgId);
                        continue;
                    }

                    ImMessage message = messageOpt.get();

                    // 解析现有已读用户ID列表
                    List<Long> readUserIds;
                    try {
                        readUserIds = parseReadUserIds(message.getReadUserIds());
                    } catch (Exception e) {
                        log.error("[MessageReadReceipt] 批量标记已读时解析已读用户ID列表失败: msgId={}, error={}", msgId, e.getMessage());
                        readUserIds = new ArrayList<>();
                    }

                    // 添加新的已读用户ID
                    int addedCount = 0;
                    for (MessageReadReceiptDTO dto : dtos) {
                        Long userId = dto.userId();
                        if (userId != null && !readUserIds.contains(userId)) {
                            readUserIds.add(userId);
                            addedCount++;
                        }
                    }

                    // 如果没有新增用户，跳过更新
                    if (addedCount == 0) {
                        log.debug("[MessageReadReceipt] 批量标记已读时无新增用户: msgId={}", msgId);
                        continue;
                    }

                    // 更新已读统计
                    message.setReadUserIds(formatReadUserIds(readUserIds));
                    message.setReadCount(readUserIds.size());
                    message.setLastReadTime(LocalDateTime.now());

                    // 保存更新
                    messageRepository.update(message);

                    totalSuccessCount += addedCount;
                    log.debug("[MessageReadReceipt] 批量标记已读成功: msgId={}, addedCount={}, totalReadCount={}", 
                            msgId, addedCount, readUserIds.size());

                } catch (Exception e) {
                    log.error("[MessageReadReceipt] 批量标记已读失败: msgId={}, error={}", msgId, e.getMessage(), e);
                    // 继续处理其他消息，不中断整个批量操作
                } finally {
                    // 释放分布式锁
                    try {
                        stringRedisTemplate.delete(lockKey);
                    } catch (Exception e) {
                        log.error("[MessageReadReceipt] 批量标记已读释放锁失败: msgId={}, error={}", msgId, e.getMessage());
                    }
                }
            }

            log.info("[MessageReadReceipt] 批量标记已读完成: totalMessages={}, totalSuccessCount={}", 
                    msgIdGroup.size(), totalSuccessCount);
            return totalSuccessCount;

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 批量标记已读失败: total={}, error={}", 
                    readReceiptDTOList.size(), e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public List<Long> getReadUserIds(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return List.of();
        }

        try {
            Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
            if (messageOpt.isEmpty()) {
                return List.of();
            }

            ImMessage message = messageOpt.get();
            return parseReadUserIds(message.getReadUserIds());

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 获取已读用户列表失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public int getReadCount(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return 0;
        }

        try {
            Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
            if (messageOpt.isEmpty()) {
                return 0;
            }

            ImMessage message = messageOpt.get();
            return message.getReadCount() != null ? message.getReadCount() : 0;

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 获取已读数量失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public LocalDateTime getLastReadTime(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return null;
        }

        try {
            Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
            if (messageOpt.isEmpty()) {
                return null;
            }

            ImMessage message = messageOpt.get();
            return message.getLastReadTime();

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 获取最后已读时间失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return null;
        }
    }

    @Override
    public boolean isReadByUser(String msgId, Long userId) {
        if (msgId == null || msgId.isBlank() || userId == null) {
            return false;
        }

        try {
            List<Long> readUserIds = getReadUserIds(msgId);
            return readUserIds.contains(userId);

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 检查用户已读状态失败: msgId={}, userId={}, error={}", 
                    msgId, userId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public Map<String, Integer> getSessionReadStatistics(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Map.of();
        }

        try {
            // 查询会话中的所有消息
            List<ImMessage> messages = messageRepository.findBySessionId(sessionId);
            
            Map<String, Integer> statistics = new HashMap<>();
            for (ImMessage message : messages) {
                String msgId = message.getId();
                int readCount = message.getReadCount() != null ? message.getReadCount() : 0;
                statistics.put(msgId, readCount);
            }

            return statistics;

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 获取会话已读统计失败: sessionId={}, error={}", 
                    sessionId, e.getMessage(), e);
            return Map.of();
        }
    }

    @Override
    public int cleanupOldReadReceipts(int daysToKeep) {
        if (daysToKeep <= 0) {
            log.warn("[MessageReadReceipt] 保留天数必须大于0: daysToKeep={}", daysToKeep);
            return 0;
        }

        try {
            LocalDateTime cutoffTime = LocalDateTime.now().minusDays(daysToKeep);
            
            // 查询指定时间之前的消息
            List<ImMessage> oldMessages = messageRepository.findBeforeTime(cutoffTime);
            
            int cleanedCount = 0;
            for (ImMessage message : oldMessages) {
                // 清空已读统计信息
                message.setReadUserIds(null);
                message.setReadCount(0);
                message.setLastReadTime(null);
                messageRepository.update(message);
                cleanedCount++;
            }

            log.info("[MessageReadReceipt] 清理已读回执数据成功: daysToKeep={}, count={}", 
                    daysToKeep, cleanedCount);
            return cleanedCount;

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 清理已读回执数据失败: daysToKeep={}, error={}", 
                    daysToKeep, e.getMessage(), e);
            return 0;
        }
    }

    /**
     * 解析已读用户ID列表
     */
    private List<Long> parseReadUserIds(String readUserIdsStr) {
        if (readUserIdsStr == null || readUserIdsStr.isBlank()) {
            return new ArrayList<>();
        }

        try {
            return objectMapper.readValue(readUserIdsStr, new TypeReference<List<Long>>() {});
        } catch (Exception e) {
            log.error("[MessageReadReceipt] 解析已读用户ID列表失败: readUserIdsStr={}, error={}", 
                    readUserIdsStr, e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 格式化已读用户ID列表
     */
    private String formatReadUserIds(List<Long> readUserIds) {
        if (readUserIds == null || readUserIds.isEmpty()) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(readUserIds);
        } catch (Exception e) {
            log.error("[MessageReadReceipt] 格式化已读用户ID列表失败: readUserIds={}, error={}", 
                    readUserIds, e.getMessage());
            return null;
        }
    }

    /**
     * 推送已读通知
     */
    private void pushReadNotification(String msgId, Long userId, String fromUserId, int readCount) {
        try {
            Map<String, Object> notification = Map.of(
                "type", "message_read",
                "msgId", msgId,
                "userId", String.valueOf(userId),
                "readCount", readCount,
                "timestamp", System.currentTimeMillis()
            );

            // 推送给发送方
            if (fromUserId != null && !fromUserId.isBlank()) {
                boolean pushed = realtimePushService.pushToUser(fromUserId, notification);
                if (pushed) {
                    log.debug("[MessageReadReceipt] 已读通知推送成功: msgId={}, fromUserId={}", msgId, fromUserId);
                } else {
                    log.warn("[MessageReadReceipt] 已读通知推送失败，发送方离线: msgId={}, fromUserId={}", msgId, fromUserId);
                }
            }

        } catch (Exception e) {
            log.error("[MessageReadReceipt] 推送已读通知失败: msgId={}, error={}", msgId, e.getMessage(), e);
        }
    }
}
