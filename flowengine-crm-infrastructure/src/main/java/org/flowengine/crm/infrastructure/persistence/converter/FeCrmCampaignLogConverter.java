package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCampaignLog;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignLogPO;

/**
 * 20261030-chenweihua
 * FeCrmCampaignLog 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmCampaignLogConverter {

    private FeCrmCampaignLogConverter() {
    }

    public static FeCrmCampaignLog toDomain(FeCrmCampaignLogPO po) {
        if (po == null) {
            return null;
        }
        FeCrmCampaignLog entity = new FeCrmCampaignLog();
        entity.setId(po.getId());
        entity.setCampaignId(po.getCampaignId());
        entity.setContent(po.getContent());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setDeptId(po.getDeptId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmCampaignLogPO toPO(FeCrmCampaignLog entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCampaignLogPO po = new FeCrmCampaignLogPO();
        po.setId(entity.getId());
        po.setCampaignId(entity.getCampaignId());
        po.setContent(entity.getContent());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setDeptId(entity.getDeptId());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
