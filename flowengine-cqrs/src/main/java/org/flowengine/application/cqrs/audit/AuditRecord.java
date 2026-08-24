package org.flowengine.application.cqrs.audit;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * 审计记录实体
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Getter
@Builder
public class AuditRecord {

    /** 链路追踪 ID */
    private final String traceId;

    /** 命令 ID */
    private final String commandId;

    /** 命令类型 */
    private final String commandType;

    /** 租户 ID */
    private final String tenantId;

    /** 操作人 ID */
    private final Long userId;

    /** 操作人姓名 */
    private final String userName;

    /** 来源 IP */
    private final String sourceIp;

    /** 来源类型 */
    private final String sourceType;

    /** 是否成功 */
    private final boolean success;

    /** 错误码 */
    private final String errorCode;

    /** 消息 */
    private final String message;

    /** 耗时（毫秒） */
    private final long elapsedMs;

    /** 时间戳 */
    private final Instant timestamp;
}
