package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AuditLog;

public interface AuditLogRepository {

    AuditLog save(AuditLog log);
}
