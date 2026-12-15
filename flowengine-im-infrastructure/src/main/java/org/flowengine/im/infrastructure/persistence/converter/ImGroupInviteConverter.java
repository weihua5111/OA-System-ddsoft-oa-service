package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.aggregate.ImGroupInvite;
import org.flowengine.im.infrastructure.persistence.po.ImGroupInvitePO;

/**
 * ImGroupInvite 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 */
public final class ImGroupInviteConverter {

    private ImGroupInviteConverter() {
    }

    public static ImGroupInvite toDomain(ImGroupInvitePO po) {
        if (po == null) {
            return null;
        }
        ImGroupInvite domain = new ImGroupInvite();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setToken(po.getToken());
        domain.setInviterId(po.getInviterId());
        domain.setInviterName(po.getInviterName());
        domain.setExpireTime(po.getExpireTime());
        domain.setMaxUses(po.getMaxUses());
        domain.setUsedCount(po.getUsedCount());
        domain.setCreateTime(po.getCreateTime());
        domain.setTenantId(po.getTenantId());
        return domain;
    }

    public static ImGroupInvitePO toPO(ImGroupInvite domain) {
        if (domain == null) {
            return null;
        }
        ImGroupInvitePO po = new ImGroupInvitePO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setToken(domain.getToken());
        po.setInviterId(domain.getInviterId());
        po.setInviterName(domain.getInviterName());
        po.setExpireTime(domain.getExpireTime());
        po.setMaxUses(domain.getMaxUses());
        po.setUsedCount(domain.getUsedCount());
        po.setCreateTime(domain.getCreateTime());
        po.setTenantId(domain.getTenantId());
        return po;
    }
}
