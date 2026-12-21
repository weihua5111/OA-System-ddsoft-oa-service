package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AuditLog;

import java.util.List;

public interface AuditLogRepository {

    AuditLog save(AuditLog log);

    List<AuditLog> findByRecord(String tenantId, String tableName, Long recordId, int limit);
}
