package org.flowengine.infrastructure.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.infrastructure.cache.ImMessageCacheService;
import org.flowengine.im.infrastructure.mapper.ImMessageMapper;
import org.flowengine.im.infrastructure.mapper.ImSessionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * IM消息已读回执服务
 * <p>
 * 负责消息已读状态的同步更新，确保：
 * 1. im_message 表的 is_read 字段正确更新
 * 2. im_session 表的 unread_count 字段同步更新
 * 3. Redis缓存中的未读计数同步清理
 * <p>
 * 使用数据库事务保证数据一致性
 *
 * @author FlowEngine
 * @date 2026-08-07
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImReadReceiptService {

    private final ImMessageMapper messageMapper;
    private final ImSessionMapper sessionMapper;
    private final ImMessageCacheService cacheService;

    /**
     * 标记单条消息已读
     *
     * @param userId  当前用户ID（接收方）
     * @param msgId   消息ID
     * @return 是否成功标记
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markAsRead(String userId, String msgId) {
        if (userId == null || msgId == null || userId.isBlank() || msgId.isBlank()) {
            log.warn("[ReadReceipt] 参数无效: userId={}, msgId={}", userId, msgId);
            return false;
        }

        try {
            // 1. 更新消息表的已读状态
            ImMessagePO message = messageMapper.selectByMsgId(msgId);
            if (message == null) {
                log.warn("[ReadReceipt] 消息不存在: msgId={}", msgId);
                return false;
            }

            String sessionId = message.getSessionId();
            
            // 检查消息是否确实发给当前用户
            if (!userId.equals(message.getToUserId()) && !userId.equals(String.valueOf(message.getToUserId()))) {
                log.warn("[ReadReceipt] 消息不属于该用户: userId={}, msgId={}, toUserId={}", userId, msgId, message.getToUserId());
                return false;
            }

            // 更新消息已读状态
            int updated = messageMapper.markAsRead(msgId);
            if (updated <= 0) {
                log.warn("[ReadReceipt] 消息已读标记失败: msgId={}", msgId);
                return false;
            }

            // 2. 更新会话表的未读计数（减1）
            if (sessionId != null && !sessionId.isBlank()) {
                updateSessionUnreadCount(sessionId, -1);
            }

            // 3. 清理Redis缓存中的未读计数
            if (sessionId != null && !sessionId.isBlank()) {
                cacheService.decrementUnreadCount(userId, sessionId, 1);
            }

            log.info("[ReadReceipt] 标记消息已读成功: userId={}, msgId={}, sessionId={}", userId, msgId, sessionId);
            return true;

        } catch (Exception e) {
            log.error("[ReadReceipt] 标记消息已读异常: userId={}, msgId={}, error={}", userId, msgId, e.getMessage(), e);
            throw e; // 事务回滚
        }
    }

    /**
     * 标记会话内所有消息已读（指定消息ID之前的所有消息）
     * <p>
     * 这是最常用的已读操作，标记与某用户会话中所有未读消息为已读
     *
     * @param userId    当前用户ID（接收方）
     * @param sessionId 会话ID
     * @param msgId     基准消息ID（此消息之前的消息都会被标记为已读）
     * @return 实际标记的消息数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int markSessionAsRead(String userId, String sessionId, String msgId) {
        if (userId == null || sessionId == null) {
            log.warn("[ReadReceipt] 参数无效: userId={}, sessionId={}", userId, sessionId);
            return 0;
        }

        try {
            // 1. 批量更新消息表的已读状态
            int updatedCount = messageMapper.markSessionAsRead(sessionId, Long.parseLong(userId), "friend");
            
            if (updatedCount <= 0) {
                log.info("[ReadReceipt] 会话无未读消息: sessionId={}", sessionId);
                return 0;
            }

            // 2. 重置会话表的未读计数为0
            sessionMapper.resetUnreadCount(sessionId);

            // 3. 清理Redis缓存中的未读计数
            cacheService.evictUnreadCount(userId, sessionId);
            // 同时设置未读计数为0
            cacheService.cacheUnreadCount(userId, sessionId, 0);

            log.info("[ReadReceipt] 标记会话已读成功: userId={}, sessionId={}, updatedCount={}", userId, sessionId, updatedCount);
            return updatedCount;

        } catch (Exception e) {
            log.error("[ReadReceipt] 标记会话已读异常: userId={}, sessionId={}, error={}", userId, sessionId, e.getMessage(), e);
            throw e; // 事务回滚
        }
    }

    /**
     * 批量标记消息已读
     *
     * @param userId 当前用户ID
     * @param msgIds 消息ID列表
     * @return 成功标记的消息数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchMarkAsRead(String userId, List<String> msgIds) {
        if (userId == null || msgIds == null || msgIds.isEmpty()) {
            log.warn("[ReadReceipt] 参数无效: userId={}, msgIds={}", userId, msgIds);
            return 0;
        }

        int successCount = 0;
        // 20260911-修复：按会话分别统计成功条数，禁止把跨会话合计扣到每个会话
        Map<String, Integer> sessionSuccessCounts = new java.util.HashMap<>();

        // 批量已读：消息详情原本在循环里逐条 selectByMsgId，一次标记 N 条就是 N 次查询。
        // 先去重批量取回并按 msgId 建索引，循环内只读内存；后续逐条 markAsRead 保持不变
        // （写操作需保留「单条失败不影响其它消息」的容错，不适合合并成一条 UPDATE）。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Map<String, ImMessagePO> messageById = new java.util.HashMap<>();
        boolean batchLoaded = true;
        try {
            List<String> distinctMsgIds = msgIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
            if (!distinctMsgIds.isEmpty()) {
                List<ImMessagePO> messages = messageMapper.selectBatchIds(distinctMsgIds);
                if (messages != null) {
                    for (ImMessagePO message : messages) {
                        if (message != null && message.getId() != null) {
                            messageById.put(message.getId(), message);
                        }
                    }
                }
            }
        } catch (Exception e) {
            batchLoaded = false;
            log.warn("[ReadReceipt] 批量查询消息失败，回退逐条查询: size={}, error={}", msgIds.size(), e.getMessage());
        }

        for (String msgId : msgIds) {
            try {
                ImMessagePO message = messageById.get(msgId);
                if (!batchLoaded && message == null) {
                    // 批量查询失败时退化为逐条查询，保证结果不丢；批量成功时不再补查，缺失即消息不存在
                    message = messageMapper.selectByMsgId(msgId);
                }
                if (message == null) {
                    continue;
                }

                // 检查消息是否确实发给当前用户
                if (!userId.equals(message.getToUserId()) && !userId.equals(String.valueOf(message.getToUserId()))) {
                    continue;
                }

                int updated = messageMapper.markAsRead(msgId);
                if (updated > 0) {
                    successCount++;
                    String sessionId = message.getSessionId();
                    if (sessionId != null && !sessionId.isBlank()) {
                        sessionSuccessCounts.merge(sessionId, 1, Integer::sum);
                    }
                }
            } catch (Exception e) {
                log.warn("[ReadReceipt] 批量标记单条消息失败: msgId={}, error={}", msgId, e.getMessage());
            }
        }

        // 按会话扣减未读
        for (Map.Entry<String, Integer> entry : sessionSuccessCounts.entrySet()) {
            String sessionId = entry.getKey();
            int delta = entry.getValue();
            try {
                updateSessionUnreadCount(sessionId, -delta);
                cacheService.evictUnreadCount(userId, sessionId);
            } catch (Exception e) {
                log.warn("[ReadReceipt] 更新会话未读计数失败: sessionId={}, error={}", sessionId, e.getMessage());
            }
        }

        log.info("[ReadReceipt] 批量标记已读完成: userId={}, total={}, success={}", userId, msgIds.size(), successCount);
        return successCount;
    }

    /**
     * 批量标记多个会话已读
     *
     * @param userId          当前用户ID
     * @param sessionIdMsgIds Map: sessionId -> 需要标记已读的最大msgId
     * @return 成功处理的会话数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchMarkSessionsAsRead(String userId, Map<String, String> sessionIdMsgIds) {
        if (userId == null || sessionIdMsgIds == null || sessionIdMsgIds.isEmpty()) {
            log.warn("[ReadReceipt] 参数无效: userId={}, sessionIdMsgIds={}", userId, sessionIdMsgIds);
            return 0;
        }

        int successCount = 0;

        for (Map.Entry<String, String> entry : sessionIdMsgIds.entrySet()) {
            String sessionId = entry.getKey();
            String msgId = entry.getValue();
            try {
                int updated = markSessionAsRead(userId, sessionId, msgId);
                if (updated >= 0) {
                    successCount++;
                }
            } catch (Exception e) {
                log.warn("[ReadReceipt] 批量标记会话已读失败: sessionId={}, error={}", sessionId, e.getMessage());
            }
        }

        log.info("[ReadReceipt] 批量标记会话已读完成: userId={}, total={}, success={}", userId, sessionIdMsgIds.size(), successCount);
        return successCount;
    }

    /**
     * 更新会话未读计数
     *
     * @param sessionId 会话ID
     * @param delta     变化量（负数表示减少）
     */
    private void updateSessionUnreadCount(String sessionId, long delta) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }

        try {
            ImSessionPO session = sessionMapper.selectById(sessionId);
            if (session == null) {
                log.warn("[ReadReceipt] 会话不存在: sessionId={}", sessionId);
                return;
            }

            Integer currentCount = session.getUnreadCount();
            if (currentCount == null) {
                currentCount = 0;
            }

            int newCount = (int) Math.max(0, currentCount + delta);
            session.setUnreadCount(newCount);
            sessionMapper.updateById(session);

            log.debug("[ReadReceipt] 更新会话未读计数: sessionId={}, old={}, new={}", sessionId, currentCount, newCount);
        } catch (Exception e) {
            log.error("[ReadReceipt] 更新会话未读计数异常: sessionId={}, error={}", sessionId, e.getMessage(), e);
        }
    }

    /**
     * 确保会话未读计数与数据库一致（修复计数漂移）
     *
     * @param sessionId 会话ID
     * @param userId    用户ID
     * @return 修复后的未读计数
     */
    @Transactional(rollbackFor = Exception.class)
    public int fixUnreadCount(String sessionId, String userId) {
        if (sessionId == null || userId == null) {
            return -1;
        }

        try {
            // 统计数据库中该会话的未读消息数量（viewerId 同 userId：已清空会话的旧消息不计入）
            // userId 落在 bigint 列，必须传数值；类型口径见 ImMessageMapper#countUnread
            long actualUnreadCount = messageMapper.countUnread(Long.parseLong(userId), userId);

            // 更新会话表的未读计数
            ImSessionPO session = sessionMapper.selectById(sessionId);
            if (session != null) {
                session.setUnreadCount((int) actualUnreadCount);
                sessionMapper.updateById(session);
            }

            // 同步更新Redis缓存
            cacheService.cacheUnreadCount(userId, sessionId, actualUnreadCount);

            log.info("[ReadReceipt] 修复未读计数: sessionId={}, userId={}, fixedCount={}", sessionId, userId, actualUnreadCount);
            return (int) actualUnreadCount;

        } catch (Exception e) {
            log.error("[ReadReceipt] 修复未读计数异常: sessionId={}, userId={}, error={}", sessionId, userId, e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 同步所有会话的未读计数到Redis缓存
     *
     * @param userId    用户ID
     * @param sessions  会话列表
     */
    public void syncUnreadCountToCache(String userId, List<ImSessionPO> sessions) {
        if (userId == null || sessions == null || sessions.isEmpty()) {
            return;
        }

        for (ImSessionPO session : sessions) {
            try {
                Long cachedCount = cacheService.getCachedUnreadCount(userId, session.getId());
                Integer dbCount = session.getUnreadCount();

                if (dbCount == null) {
                    dbCount = 0;
                }

                // 如果缓存不存在或与数据库不一致，则同步
                if (cachedCount == null || !cachedCount.equals(dbCount.longValue())) {
                    cacheService.cacheUnreadCount(userId, session.getId(), dbCount);
                    log.debug("[ReadReceipt] 同步未读计数到缓存: userId={}, sessionId={}, count={}", userId, session.getId(), dbCount);
                }
            } catch (Exception e) {
                log.warn("[ReadReceipt] 同步未读计数到缓存失败: userId={}, sessionId={}, error={}", userId, session.getId(), e.getMessage());
            }
        }
    }
}
