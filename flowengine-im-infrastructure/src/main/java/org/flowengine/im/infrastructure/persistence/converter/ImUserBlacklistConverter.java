package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.entity.ImUserBlacklist;
import org.flowengine.im.infrastructure.persistence.po.ImUserBlacklistPO;

/**
 * ImUserBlacklist 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 */
public final class ImUserBlacklistConverter {

    private ImUserBlacklistConverter() {
    }

    public static ImUserBlacklist toDomain(ImUserBlacklistPO po) {
        if (po == null) {
            return null;
        }
        ImUserBlacklist domain = new ImUserBlacklist();
        domain.setId(po.getId());
        domain.setUserId(po.getUserId());
        domain.setBlockedUserId(po.getBlockedUserId());
        domain.setCreateTime(po.getCreateTime());
        domain.setTenantId(po.getTenantId());
        return domain;
    }

    public static ImUserBlacklistPO toPO(ImUserBlacklist domain) {
        if (domain == null) {
            return null;
        }
        ImUserBlacklistPO po = new ImUserBlacklistPO();
        po.setId(domain.getId());
        po.setUserId(domain.getUserId());
        po.setBlockedUserId(domain.getBlockedUserId());
        po.setCreateTime(domain.getCreateTime());
        po.setTenantId(domain.getTenantId());
        return po;
    }
}
