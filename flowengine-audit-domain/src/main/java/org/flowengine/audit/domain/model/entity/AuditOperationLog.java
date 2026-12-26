package org.flowengine.audit.domain.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作留痕（写操作前后值）。不继承 AuditEntity：日志本身不需要乐观锁与更新审计字段。
 */
@Data
public class AuditOperationLog {

    private String id;

    private String module;

    private String action;

    private String bizId;

    private String bizCode;

    private String summary;

    private String detailJson;

    private String operator;

    private String operatorName;

    private LocalDateTime createdAt;
}