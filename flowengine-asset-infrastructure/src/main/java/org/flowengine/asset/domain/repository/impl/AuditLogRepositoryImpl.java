package org.flowengine.asset.domain.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AuditLog;
import org.flowengine.asset.domain.model.repository.AuditLogRepository;
import org.flowengine.infrastructure.asset.mapper.AuditLogMapper;
import org.flowengine.infrastructure.asset.persistence.AuditLogPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AuditLogRepositoryImpl implements AuditLogRepository {

    private final AuditLogMapper mapper;

    @Override
    public AuditLog save(AuditLog log) {
        AuditLogPO po = PoBridge.toPo(log, AuditLogPO.class);
        mapper.insert(po);
        log.setId(po.getId());
        return log;
    }
}
