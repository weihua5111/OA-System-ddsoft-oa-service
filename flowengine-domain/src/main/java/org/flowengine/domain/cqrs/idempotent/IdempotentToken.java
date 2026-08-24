package org.flowengine.domain.cqrs.idempotent;

import java.time.LocalDateTime;

/**
 * 幂等令牌
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务110
 */
public class IdempotentToken {

    private final String commandId;
    private final String result;
    private final LocalDateTime acquiredAt;
    private final long ttlSeconds;

    public IdempotentToken(String commandId, String result, LocalDateTime acquiredAt, long ttlSeconds) {
        this.commandId = commandId;
        this.result = result;
        this.acquiredAt = acquiredAt;
        this.ttlSeconds = ttlSeconds;
    }

    public String getCommandId() { return commandId; }
    public String getResult() { return result; }
    public LocalDateTime getAcquiredAt() { return acquiredAt; }
    public long getTtlSeconds() { return ttlSeconds; }
}
