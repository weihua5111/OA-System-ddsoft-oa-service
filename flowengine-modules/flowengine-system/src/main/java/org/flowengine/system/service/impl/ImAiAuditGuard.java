package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.ImAiAuditLog;
import org.flowengine.system.mapper.ImAiAuditLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM AI 安全底座：操作审计留痕 + 轻量滑动窗口限流。
 * 20261227-chenweihua：
 * 1) 审计写入失败只记日志，不阻断业务，避免审计库抖动放大为聊天不可用；
 * 2) 限流按「用户 + 桶」在单实例内存中计数，用于保护模型网关与推荐计算，不替代网关自身配额。
 */
@Component
@RequiredArgsConstructor
public class ImAiAuditGuard {

    private static final Logger log = LoggerFactory.getLogger(ImAiAuditGuard.class);

    /** 滑动窗口长度：1 分钟 */
    private static final long WINDOW_MS = 60_000L;
    /** detail 字段与表结构 varchar(1000) 对齐 */
    private static final int MAX_DETAIL = 1000;

    private final ImAiAuditLogMapper auditLogMapper;

    /** key = userId:bucket，value = 窗口内调用时间戳队列（升序） */
    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    /**
     * 记录一条 AI 操作审计。
     *
     * @param tenantId    租户
     * @param userId      操作人
     * @param action      动作码（如 im.ai.todo.persist）
     * @param sessionId   关联会话（可空）
     * @param sessionType 会话类型（可空）
     * @param blocked     是否被拦截/降级
     * @param durationMs  耗时毫秒
     * @param detail      摘要（不含明文敏感内容）
     */
    public void record(String tenantId, Long userId, String action, String sessionId,
                       String sessionType, boolean blocked, long durationMs, String detail) {
        try {
            ImAiAuditLog row = new ImAiAuditLog();
            row.setTenantId(tenantId);
            row.setUserId(userId);
            row.setAction(action);
            row.setSessionId(truncate(sessionId, 64));
            row.setSessionType(truncate(sessionType, 16));
            row.setBlocked(blocked);
            row.setDurationMs((int) Math.max(0, Math.min(durationMs, Integer.MAX_VALUE)));
            row.setDetail(truncate(detail, MAX_DETAIL));
            row.setCreatedAt(LocalDateTime.now());
            auditLogMapper.insert(row);
        } catch (Exception ex) {
            // 审计失败不影响主流程，仅告警；下一轮可继续正常记录
            log.warn("[IM-AI-AUDIT] 审计写入失败: action={}, userId={}, err={}", action, userId, ex.getMessage());
        }
    }

    /**
     * 滑动窗口限流：同一用户在 1 分钟内最多调用 maxPerMinute 次。
     * 20261227-chenweihua：仅拦截明显异常的高频调用（如循环刷模型接口），正常聊天交互不会触发。
     *
     * @param userId       当前用户
     * @param bucket       限流桶（如 digest / faq-draft）
     * @param maxPerMinute 每分钟上限
     */
    public void checkRate(Long userId, String bucket, int maxPerMinute) {
        if (userId == null || maxPerMinute <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        long cutoff = now - WINDOW_MS;
        Deque<Long> deque = windows.computeIfAbsent(userId + ":" + bucket, key -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= maxPerMinute) {
                throw new ServiceException("[IM_AI_RATE_LIMIT] AI 调用过于频繁，请稍后再试");
            }
            deque.addLast(now);
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
