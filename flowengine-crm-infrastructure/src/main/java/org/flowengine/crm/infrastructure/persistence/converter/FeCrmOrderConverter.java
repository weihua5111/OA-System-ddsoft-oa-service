package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.infrastructure.persistence.FeCrmOrderPO;

/**
 * FeCrmOrder 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在 infrastructure 侧，领域实体保持纯 POJO。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 *
 * <p>jsonb 列（products / team）在两侧都是文本，原样搬运即可，
 * 序列化与反序列化由出参序列化器和持久化层的类型处理器分别负责。
 */
public final class FeCrmOrderConverter {

    private FeCrmOrderConverter() {
    }

    public static FeCrmOrder toDomain(FeCrmOrderPO po) {
        if (po == null) {
            return null;
        }
        FeCrmOrder entity = new FeCrmOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setOrderName(po.getOrderName());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setOpportunityId(po.getOpportunityId());
        entity.setOpportunityName(po.getOpportunityName());
        entity.setAmount(po.getAmount());
        entity.setProducts(po.getProducts());
        entity.setOrderStatus(po.getOrderStatus());
        entity.setPayStatus(po.getPayStatus());
        entity.setDeliveryStatus(po.getDeliveryStatus());
        entity.setOrderDate(po.getOrderDate());
        entity.setDeliveryDate(po.getDeliveryDate());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setTeam(po.getTeam());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setIsTop(po.getIsTop());
        return entity;
    }

    public static FeCrmOrderPO toPO(FeCrmOrder entity) {
        if (entity == null) {
            return null;
        }
        FeCrmOrderPO po = new FeCrmOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setOrderName(entity.getOrderName());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setOpportunityId(entity.getOpportunityId());
        po.setOpportunityName(entity.getOpportunityName());
        po.setAmount(entity.getAmount());
        po.setProducts(entity.getProducts());
        po.setOrderStatus(entity.getOrderStatus());
        po.setPayStatus(entity.getPayStatus());
        po.setDeliveryStatus(entity.getDeliveryStatus());
        po.setOrderDate(entity.getOrderDate());
        po.setDeliveryDate(entity.getDeliveryDate());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setTeam(entity.getTeam());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setIsTop(entity.getIsTop());
        return po;
    }
}
