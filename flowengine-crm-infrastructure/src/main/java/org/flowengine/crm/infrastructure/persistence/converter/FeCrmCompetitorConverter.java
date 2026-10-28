package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCompetitor;
import org.flowengine.crm.infrastructure.persistence.FeCrmCompetitorPO;

/**
 * 20261026-chenweihua
 * FeCrmCompetitor 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmCompetitorConverter {

    private FeCrmCompetitorConverter() {
    }

    public static FeCrmCompetitor toDomain(FeCrmCompetitorPO po) {
        if (po == null) {
            return null;
        }
        FeCrmCompetitor entity = new FeCrmCompetitor();
        entity.setId(po.getId());
        entity.setCompetitorNo(po.getCompetitorNo());
        entity.setCompetitorName(po.getCompetitorName());
        entity.setWebsite(po.getWebsite());
        entity.setIndustry(po.getIndustry());
        entity.setScale(po.getScale());
        entity.setProvince(po.getProvince());
        entity.setCity(po.getCity());
        entity.setCompanyIntro(po.getCompanyIntro());
        entity.setAdvantage(po.getAdvantage());
        entity.setDisadvantage(po.getDisadvantage());
        entity.setStrategy(po.getStrategy());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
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

    public static FeCrmCompetitorPO toPO(FeCrmCompetitor entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCompetitorPO po = new FeCrmCompetitorPO();
        po.setId(entity.getId());
        po.setCompetitorNo(entity.getCompetitorNo());
        po.setCompetitorName(entity.getCompetitorName());
        po.setWebsite(entity.getWebsite());
        po.setIndustry(entity.getIndustry());
        po.setScale(entity.getScale());
        po.setProvince(entity.getProvince());
        po.setCity(entity.getCity());
        po.setCompanyIntro(entity.getCompanyIntro());
        po.setAdvantage(entity.getAdvantage());
        po.setDisadvantage(entity.getDisadvantage());
        po.setStrategy(entity.getStrategy());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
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
}
