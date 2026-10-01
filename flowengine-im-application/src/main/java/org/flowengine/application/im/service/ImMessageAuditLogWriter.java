package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.infrastructure.mapper.ImMessageAuditLogMapper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * IM消息审计日志异步写入器
 * <p>
 * G1-1 修复：从 {@link ImMessageAuditLogService} 中抽出独立的 {@code @Async} 承载 Bean。
 * {@code @Async} 只有经过 Spring 代理的跨 Bean 调用才生效，原实现在同类内
 * {@code this.logMessageOperation(...)} 自调用会绕过代理导致异步失效——
 * 审计日志变成同步 DB 写、且失败会冒泡进发消息主流程事务。
 * 本类保证：
 * 1. 异步执行（imPushExecutor 线程池），与主流程完全解耦；
 * 2. 内部吞掉全部异常仅记日志，绝不向上抛出阻断主业务；
 * 3. 独立事务执行（异步线程无外层事务），失败不影响消息落库。
 *
 * @author FlowEngine
 * @date 2026-10-01
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImMessageAuditLogWriter {

    private final ImMessageAuditLogMapper auditLogMapper;

    /**
     * 异步落库审计日志。
     *
     * @param auditLog 审计日志实体（调用方需在同步线程内完成 request 信息采集）
     */
    @Async("imPushExecutor")
    public void write(ImMessageAuditLog auditLog) {
        try {
            if (auditLog == null) {
                log.warn("[AuditLog] 审计日志为空，跳过写入");
                return;
            }
            if (auditLog.getOperationTime() == null) {
                auditLog.setOperationTime(java.time.LocalDateTime.now());
            }
            auditLogMapper.insert(auditLog);
            log.debug("[AuditLog] 记录消息审计日志: operation={}, msgId={}", auditLog.getOperation(), auditLog.getMsgId());
        } catch (Exception e) {
            // 审计日志失败只记录，绝不影响消息主流程
            log.error("[AuditLog] 记录消息审计日志失败: {}", e.getMessage(), e);
        }
    }
}