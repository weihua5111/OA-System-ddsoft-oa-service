package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.infrastructure.persistence.FePartnerPerformancePO;

/**
 * FePartnerPerformance 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：supplier/Q/C/D/S/total/grade/trend 同名直映（A.31）。
 */
public final class FePartnerPerformanceConverter {

    private FePartnerPerformanceConverter() {
    }

    public static FePartnerPerformance toDomain(FePartnerPerformancePO po) {
        if (po == null) {
            return null;
        }
        FePartnerPerformance entity = new FePartnerPerformance();
        entity.setId(po.getId());
        entity.setSupplier(po.getSupplier());
        entity.setQ(po.getQ());
        entity.setC(po.getC());
        entity.setD(po.getD());
        entity.setS(po.getS());
        entity.setTotal(po.getTotal());
        entity.setGrade(po.getGrade());
        entity.setTrend(po.getTrend());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setVersion(po.getVersion());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerPerformancePO toPO(FePartnerPerformance entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPerformancePO po = new FePartnerPerformancePO();
        po.setId(entity.getId());
        po.setSupplier(entity.getSupplier());
        po.setQ(entity.getQ());
        po.setC(entity.getC());
        po.setD(entity.getD());
        po.setS(entity.getS());
        po.setTotal(entity.getTotal());
        po.setGrade(entity.getGrade());
        po.setTrend(entity.getTrend());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setVersion(entity.getVersion());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}