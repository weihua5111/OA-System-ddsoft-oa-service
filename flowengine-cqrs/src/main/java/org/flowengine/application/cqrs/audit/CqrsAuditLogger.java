package org.flowengine.application.cqrs.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * CQRS 审计日志器
 * <p>
 * 默认实现：内存缓冲 + 异步打印
 * <p>
 * 生产环境推荐：接入 Kafka / 数据库 / ELK 等持久化设施
 * <p>
 * 审计内容：
 * <ul>
 *   <li>traceId、commandId、commandType（链路追踪）</li>
 *   <li>tenantId、userId、userName（多租户 + 权限审计）</li>
 *   <li>sourceIp、userAgent、sourceType（来源审计）</li>
 *   <li>success、errorCode、message、elapsedMs（结果审计）</li>
 * </ul>
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CqrsAuditLogger {

    private final CqrsProperties properties;

    /**
     * 内存审计缓冲（最近 N 条，仅用于调试与查询）。
     * <p>
     * 使用 {@link ConcurrentLinkedDeque} 实现高性能 FIFO：
     * <ul>
     *   <li>{@code pollFirst()} O(1) 删除头部</li>
     *   <li>{@code addLast()} O(1) 添加尾部</li>
     *   <li>无锁并发安全</li>
     * </ul>
     */
    private final Deque<AuditRecord> recentRecords = new ConcurrentLinkedDeque<>();

    /** 当前缓冲大小（用于 O(1) 大小限制判断，避免 size() 遍历） */
    private final AtomicInteger currentSize = new AtomicInteger(0);

    private static final int MAX_RECENT = 1000;

    /**
     * 记录命令审计
     */
    public <R extends ICommandResult> void record(DispatchContext ctx, ICommand command, R result) {
        if (!properties.getAudit().isEnabled()) {
            return;
        }
        try {
            AuditRecord record = AuditRecord.builder()
                    .traceId(ctx.getTraceId())
                    .commandId(ctx.getCommandId())
                    .commandType(ctx.getCommandType())
                    .tenantId(ctx.getTenantId())
                    .userId(ctx.getUserId())
                    .userName(ctx.getUserName())
                    .sourceIp(ctx.getSourceIp())
                    .sourceType(ctx.getSourceType())
                    .success(result != null && result.isSuccess())
                    .errorCode(result != null ? result.getErrorCode() : null)
                    .message(result != null ? result.getMessage() : null)
                    .elapsedMs(ctx.getElapsedMs())
                    .timestamp(Instant.now())
                    .build();

            // 写入最近缓冲
            addRecent(record);

            // 输出日志（INFO 或 WARN）
            if (record.isSuccess()) {
                log.info("[CQRS-AUDIT] command={} success=true elapsed={}ms user={} tenant={} traceId={}",
                        record.getCommandType(), record.getElapsedMs(),
                        record.getUserName(), record.getTenantId(), record.getTraceId());
            } else {
                log.warn("[CQRS-AUDIT] command={} success=false errorCode={} message={} elapsed={}ms user={} tenant={} traceId={}",
                        record.getCommandType(), record.getErrorCode(), record.getMessage(),
                        record.getElapsedMs(), record.getUserName(), record.getTenantId(),
                        record.getTraceId());
            }

            // 持久化扩展点（可由子类实现或外部 Bean 接管）
            onPersist(record);

        } catch (Exception e) {
            log.error("记录审计日志失败，不影响主流程: commandType={}",
                    ctx.getCommandType(), e);
        }
    }

    /**
     * 持久化扩展点
     * <p>
     * 默认 no-op。生产环境可注入数据库/Kafka 持久化实现
     */
    protected void onPersist(AuditRecord record) {
        // no-op by default
    }

    /**
     * 获取最近审计记录（用于调试与查询）
     */
    public List<AuditRecord> getRecent(int limit) {
        if (currentSize.get() == 0 || limit <= 0) {
            return Collections.emptyList();
        }
        // 从尾部反向遍历最多 limit 条（FIFO 后进的在尾部）
        List<AuditRecord> all = new ArrayList<>(recentRecords);
        int size = all.size();
        int from = Math.max(0, size - limit);
        return new ArrayList<>(all.subList(from, size));
    }

    /**
     * 获取最近失败审计记录
     */
    public List<AuditRecord> getRecentFailures(int limit) {
        if (currentSize.get() == 0 || limit <= 0) {
            return Collections.emptyList();
        }
        // 倒序遍历：尾部为最新记录
        List<AuditRecord> all = new ArrayList<>(recentRecords);
        List<AuditRecord> failures = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && failures.size() < limit; i--) {
            AuditRecord r = all.get(i);
            if (!r.isSuccess()) {
                failures.add(r);
            }
        }
        return failures;
    }

    /**
     * 根据 traceId 查询审计记录
     */
    public List<AuditRecord> findByTraceId(String traceId) {
        if (traceId == null || currentSize.get() == 0) {
            return Collections.emptyList();
        }
        return recentRecords.stream()
                .filter(r -> traceId.equals(r.getTraceId()))
                .toList();
    }

    /**
     * 根据 commandId 查询审计记录
     */
    public List<AuditRecord> findByCommandId(String commandId) {
        if (commandId == null || currentSize.get() == 0) {
            return Collections.emptyList();
        }
        return recentRecords.stream()
                .filter(r -> commandId.equals(r.getCommandId()))
                .toList();
    }

    /**
     * 清空审计记录
     */
    public void clear() {
        recentRecords.clear();
        currentSize.set(0);
    }

    /**
     * 添加到缓冲（FIFO + 大小限制）
     */
    private void addRecent(AuditRecord record) {
        recentRecords.addLast(record);
        int newSize = currentSize.incrementAndGet();
        // 超出限制则丢弃头部（O(1)）
        while (newSize > MAX_RECENT) {
            if (recentRecords.pollFirst() != null) {
                newSize = currentSize.decrementAndGet();
            } else {
                break;
            }
        }
    }
}
