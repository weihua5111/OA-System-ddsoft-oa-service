package org.flowengine.infrastructure.notice.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.notice.persistence.SysUserChannelConfigPO;
import org.flowengine.notice.domain.model.entity.SysUserChannelConfig;

/** SysUserChannelConfig 领域实体 ↔ 持久化对象转换器（M4 notice 批：字段集差分=0；本域只读，仍全套承接）。 */
public final class SysUserChannelConfigConverter {

    private SysUserChannelConfigConverter() {
    }

    public static SysUserChannelConfig toDomain(SysUserChannelConfigPO po) {
        if (po == null) {
            return null;
        }
        SysUserChannelConfig entity = new SysUserChannelConfig();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setConfigType(po.getConfigType());
        entity.setConfigContent(po.getConfigContent());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setTenantId(po.getTenantId());
        return entity;
    }

    public static SysUserChannelConfigPO toPO(SysUserChannelConfig entity) {
        if (entity == null) {
            return null;
        }
        SysUserChannelConfigPO po = new SysUserChannelConfigPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setConfigType(entity.getConfigType());
        po.setConfigContent(entity.getConfigContent());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        po.setTenantId(entity.getTenantId());
        return po;
    }

    /** 落库回填：与其余三转换器口径统一（本域当前只读，预留写入路径时语义一致）。 */
    public static void copyBackToDomain(SysUserChannelConfigPO po, SysUserChannelConfig entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setConfigType(po.getConfigType());
        entity.setConfigContent(po.getConfigContent());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setTenantId(po.getTenantId());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表。 */
    public static List<SysUserChannelConfig> toDomainList(List<SysUserChannelConfigPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SysUserChannelConfigConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
