package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkOrderPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * FeCrmWorkOrder 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmWorkOrderConverter {

    private FeCrmWorkOrderConverter() {
    }

    public static FeCrmWorkOrder toDomain(FeCrmWorkOrderPO po) {
        if (po == null) {
            return null;
        }
        FeCrmWorkOrder entity = new FeCrmWorkOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setTitle(po.getTitle());
        entity.setOrderType(po.getOrderType());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setContactId(po.getContactId());
        entity.setContactName(po.getContactName());
        entity.setStatus(po.getStatus());
        entity.setPriority(po.getPriority());
        entity.setContent(po.getContent());
        entity.setProcessResult(po.getProcessResult());
        entity.setHandlerId(po.getHandlerId());
        entity.setHandlerName(po.getHandlerName());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setDeptId(po.getDeptId());
        entity.setFinishTime(po.getFinishTime());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static List<FeCrmWorkOrder> toDomainList(List<FeCrmWorkOrderPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(FeCrmWorkOrderConverter::toDomain).toList();
    }

    public static FeCrmWorkOrderPO toPO(FeCrmWorkOrder entity) {
        if (entity == null) {
            return null;
        }
        FeCrmWorkOrderPO po = new FeCrmWorkOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setTitle(entity.getTitle());
        po.setOrderType(entity.getOrderType());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setContactId(entity.getContactId());
        po.setContactName(entity.getContactName());
        po.setStatus(entity.getStatus());
        po.setPriority(entity.getPriority());
        po.setContent(entity.getContent());
        po.setProcessResult(entity.getProcessResult());
        po.setHandlerId(entity.getHandlerId());
        po.setHandlerName(entity.getHandlerName());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setDeptId(entity.getDeptId());
        po.setFinishTime(entity.getFinishTime());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    public static List<FeCrmWorkOrderPO> toPOList(List<FeCrmWorkOrder> entityList) {
        if (entityList == null) {
            return List.of();
        }
        return entityList.stream().map(FeCrmWorkOrderConverter::toPO).toList();
    }

    /**
     * 逻辑删除：只置 del_flag，不动其它列。
     * 删除走单列 UPDATE 而不是整行 update ——
     * 整行更新会把并发修改的字段用旧值覆盖回去，删一条工单顺手改掉它的处理结果。
     */
    public static FeCrmWorkOrderPO toDeletedPO(FeCrmWorkOrder entity) {
        // 单对象口径：null→null（与 toDomain/toPO 一致；列表版 null→空列表属刻意双口径）
        if (entity == null) {
            return null;
        }
        FeCrmWorkOrderPO po = new FeCrmWorkOrderPO();
        po.setId(entity.getId());
        po.setDelFlag("1");
        po.setUpdateTime(LocalDateTime.now());
        return po;
    }
}
