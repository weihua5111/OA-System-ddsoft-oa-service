package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerTicket;
import org.flowengine.partner.infrastructure.persistence.FePartnerTicketPO;

/**
 * FePartnerTicket 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：partner/type/title/priority/status/assignee 同名直映（A.29）。
 */
public final class FePartnerTicketConverter {

    private FePartnerTicketConverter() {
    }

    public static FePartnerTicket toDomain(FePartnerTicketPO po) {
        if (po == null) {
            return null;
        }
        FePartnerTicket entity = new FePartnerTicket();
        entity.setId(po.getId());
        entity.setPartner(po.getPartner());
        entity.setType(po.getType());
        entity.setTitle(po.getTitle());
        entity.setPriority(po.getPriority());
        entity.setStatus(po.getStatus());
        entity.setAssignee(po.getAssignee());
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

    public static FePartnerTicketPO toPO(FePartnerTicket entity) {
        if (entity == null) {
            return null;
        }
        FePartnerTicketPO po = new FePartnerTicketPO();
        po.setId(entity.getId());
        po.setPartner(entity.getPartner());
        po.setType(entity.getType());
        po.setTitle(entity.getTitle());
        po.setPriority(entity.getPriority());
        po.setStatus(entity.getStatus());
        po.setAssignee(entity.getAssignee());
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