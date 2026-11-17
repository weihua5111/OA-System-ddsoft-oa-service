package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderAuditPO;

/**
 * 采购流程审计实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：at 带小时边界转换；其余直映射。
 */
public final class FeTenderAuditConverter {

    private FeTenderAuditConverter() {
    }

    public static FeTenderAudit toDomain(FeTenderAuditPO po) {
        if (po == null) {
            return null;
        }
        FeTenderAudit e = new FeTenderAudit();
        e.setId(po.getId());
        e.setAt(TenderConverterSupport.formatDateTime(po.getAt()));
        e.setActor(po.getActor());
        e.setRole(po.getRole());
        e.setAction(po.getAction());
        e.setTarget(po.getTarget());
        e.setResult(po.getResult());
        e.setIp(po.getIp());
        e.setTraceId(po.getTraceId());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderAuditPO toPO(FeTenderAudit e) {
        if (e == null) {
            return null;
        }
        FeTenderAuditPO po = new FeTenderAuditPO();
        po.setId(e.getId());
        po.setAt(TenderConverterSupport.parseDateTime(e.getAt(), "操作时间"));
        po.setActor(e.getActor());
        po.setRole(e.getRole());
        po.setAction(e.getAction());
        po.setTarget(e.getTarget());
        po.setResult(e.getResult());
        po.setIp(e.getIp());
        po.setTraceId(e.getTraceId());
        po.setRemark(e.getRemark());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setUpdateBy(e.getUpdateBy());
        po.setUpdateTime(e.getUpdateTime());
        return po;
    }
}