package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPlanPO;

/**
 * 20261026-chenweihua
 * FeCrmPaymentPlan 领域实体 ↔ 持久化对象转换器（映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmPaymentPlanConverter {

    private FeCrmPaymentPlanConverter() {
    }

    public static FeCrmPaymentPlan toDomain(FeCrmPaymentPlanPO po) {
        if (po == null) {
            return null;
        }
        FeCrmPaymentPlan entity = new FeCrmPaymentPlan();
        entity.setId(po.getId());
        entity.setPlanNo(po.getPlanNo());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setOrderId(po.getOrderId());
        entity.setOrderNo(po.getOrderNo());
        entity.setPlanAmount(po.getPlanAmount());
        entity.setReceivedAmount(po.getReceivedAmount());
        entity.setPlanDate(po.getPlanDate());
        entity.setStatus(po.getStatus());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setPeriod(po.getPeriod());
        entity.setDeptId(po.getDeptId());
        return entity;
    }

    public static FeCrmPaymentPlanPO toPO(FeCrmPaymentPlan entity) {
        if (entity == null) {
            return null;
        }
        FeCrmPaymentPlanPO po = new FeCrmPaymentPlanPO();
        po.setId(entity.getId());
        po.setPlanNo(entity.getPlanNo());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setOrderId(entity.getOrderId());
        po.setOrderNo(entity.getOrderNo());
        po.setPlanAmount(entity.getPlanAmount());
        po.setReceivedAmount(entity.getReceivedAmount());
        po.setPlanDate(entity.getPlanDate());
        po.setStatus(entity.getStatus());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setPeriod(entity.getPeriod());
        po.setDeptId(entity.getDeptId());
        return po;
    }
}
