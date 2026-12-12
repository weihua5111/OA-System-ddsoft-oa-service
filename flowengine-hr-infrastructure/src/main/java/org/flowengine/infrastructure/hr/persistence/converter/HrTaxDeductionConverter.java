package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.infrastructure.hr.persistence.HrTaxDeductionPO;

/**
 * HrTaxDeduction 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrTaxDeductionConverter {

    private HrTaxDeductionConverter() {
    }

    public static HrTaxDeduction toDomain(HrTaxDeductionPO po) {
        if (po == null) {
            return null;
        }
        HrTaxDeduction entity = new HrTaxDeduction();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setKind(po.getKind());
        entity.setMonthlyAmount(po.getMonthlyAmount());
        entity.setYear(po.getYear());
        entity.setReviewed(po.getReviewed());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static HrTaxDeductionPO toPO(HrTaxDeduction entity) {
        if (entity == null) {
            return null;
        }
        HrTaxDeductionPO po = new HrTaxDeductionPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setKind(entity.getKind());
        po.setMonthlyAmount(entity.getMonthlyAmount());
        po.setYear(entity.getYear());
        po.setReviewed(entity.getReviewed());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
