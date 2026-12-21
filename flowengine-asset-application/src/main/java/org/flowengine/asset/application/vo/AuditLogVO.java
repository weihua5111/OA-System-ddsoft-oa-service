package org.flowengine.asset.application.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 字段级审计出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class AuditLogVO {
    private String id;
    private String tableName;
    private String recordId;
    private String action;
    private String changes;
    private String operatorName;
    private LocalDateTime operationTime;
}
