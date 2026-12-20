package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.domain.model.entity.AssetEvent;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AuditLog;
import org.flowengine.asset.domain.model.repository.AssetEventRepository;
import org.flowengine.asset.domain.model.repository.AuditLogRepository;
import org.flowengine.asset.domain.service.AuditDiff;
import org.flowengine.common.json.utils.JsonUtils;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

/**
 * 审计与事件写入。20261219-chenweihua：与业务写入同事务，
 * 回滚时流水一并回滚，避免「状态没变但流水说变了」。
 */
@Component
@RequiredArgsConstructor
public class AssetLogWriter {

    private static final Set<String> SENSITIVE_FIELDS = Set.of(
            "originalValue", "netValue", "accumulatedDepreciation", "impairment",
            "salvageRate", "repairCost", "bankAccount");

    private final AuditLogRepository auditLogRepository;
    private final AssetEventRepository eventRepository;

    public void audit(AssetContext ctx, String table, Long recordId, String action,
                      Map<String, Object> before, Map<String, Object> after) {
        AuditLog log = new AuditLog();
        log.setTableName(table);
        log.setRecordId(recordId);
        log.setAction(action);
        log.setChanges(AuditDiff.diff(before, after, SENSITIVE_FIELDS));
        log.setOperator(ctx.userId());
        log.setOperatorName(String.valueOf(ctx.userId()));
        log.setOperationTime(LocalDateTime.now());
        log.setTenantId(ctx.tenantId());
        log.setCreateBy(ctx.userId());
        log.setCreateTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }

    public void event(AssetContext ctx, AssetInfo info, String eventType,
                      String fromValue, String toValue, String remark) {
        AssetEvent event = new AssetEvent();
        event.setAssetId(info.getId());
        event.setAssetNo(info.getAssetNo());
        event.setEventType(eventType);
        event.setFromValue(fromValue);
        event.setToValue(toValue);
        event.setBillId(null);
        event.setEventTime(LocalDateTime.now());
        event.setDeptId(info.getDeptId());
        event.setLocationId(info.getLocationId());
        event.setOperator(ctx.userId());
        event.setRemark(remark);
        event.setTenantId(ctx.tenantId());
        event.setCreateBy(ctx.userId());
        event.setCreateTime(LocalDateTime.now());
        eventRepository.save(event);
    }

    /** 扩展属性差异只登记 key 与是否变化，内容里的金额不走审计详情 */
    public Map<String, Object> extSnapshot(String extJson) {
        if (extJson == null || extJson.isBlank()) {
            return Map.of();
        }
        Object parsed = JsonUtils.parseObject(extJson, Object.class);
        return parsed instanceof Map<?, ?> map ? JsonUtils.parseObject(JsonUtils.toJsonString(map), Map.class) : Map.of();
    }
}
