package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AuditLog;
import org.flowengine.asset.domain.model.repository.AuditLogRepository;
import org.flowengine.infrastructure.asset.mapper.AuditLogMapper;
import org.flowengine.infrastructure.asset.persistence.AuditLogPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class AuditLogRepositoryImpl implements AuditLogRepository {

    private static final int MAX_QUERY_LIMIT = 500;

    private final AuditLogMapper mapper;

    @Override
    public AuditLog save(AuditLog log) {
        AuditLogPO po = PoBridge.toPo(log, AuditLogPO.class);
        mapper.insert(po);
        log.setId(po.getId());
        return log;
    }

    /** 20261220-chenweihua：limit 走 int 钳制后拼接，禁止外部字符串进入 SQL */
    @Override
    public List<AuditLog> findByRecord(String tenantId, String tableName, Long recordId, int limit) {
        int size = Math.max(1, Math.min(limit, MAX_QUERY_LIMIT));
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AuditLogPO>()
                .select(AuditLogPO::getId, AuditLogPO::getTableName, AuditLogPO::getRecordId,
                        AuditLogPO::getAction, AuditLogPO::getChanges,
                        AuditLogPO::getOperatorName, AuditLogPO::getOperationTime)
                .eq(AuditLogPO::getTenantId, tenantId)
                .eq(AuditLogPO::getDelFlag, "0")
                .eq(AuditLogPO::getTableName, tableName)
                .eq(AuditLogPO::getRecordId, recordId)
                .orderByDesc(AuditLogPO::getOperationTime)
                .last("LIMIT " + size)), AuditLog.class);
    }
}
