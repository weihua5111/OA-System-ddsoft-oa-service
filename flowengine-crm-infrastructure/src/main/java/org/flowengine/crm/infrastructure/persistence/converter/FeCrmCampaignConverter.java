package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCampaign;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignPO;

/**
 * 20261026-chenweihua
 * FeCrmCampaign 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmCampaignConverter {

    private FeCrmCampaignConverter() {
    }

    public static FeCrmCampaign toDomain(FeCrmCampaignPO po) {
        if (po == null) {
            return null;
        }
        FeCrmCampaign entity = new FeCrmCampaign();
        entity.setId(po.getId());
        entity.setCampaignNo(po.getCampaignNo());
        entity.setCampaignName(po.getCampaignName());
        entity.setCampaignType(po.getCampaignType());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setStatus(po.getStatus());
        entity.setBudget(po.getBudget());
        entity.setActualCost(po.getActualCost());
        entity.setTargetCount(po.getTargetCount());
        entity.setActualCount(po.getActualCount());
        entity.setContent(po.getContent());
        entity.setSummary(po.getSummary());
        entity.setAddress(po.getAddress());
        entity.setExpectedIncome(po.getExpectedIncome());
        entity.setActualIncome(po.getActualIncome());
        entity.setParticipants(po.getParticipants());
        entity.setSummaryBy(po.getSummaryBy());
        entity.setSummaryByName(po.getSummaryByName());
        entity.setSummaryTime(po.getSummaryTime());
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

    public static FeCrmCampaignPO toPO(FeCrmCampaign entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCampaignPO po = new FeCrmCampaignPO();
        po.setId(entity.getId());
        po.setCampaignNo(entity.getCampaignNo());
        po.setCampaignName(entity.getCampaignName());
        po.setCampaignType(entity.getCampaignType());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setStatus(entity.getStatus());
        po.setBudget(entity.getBudget());
        po.setActualCost(entity.getActualCost());
        po.setTargetCount(entity.getTargetCount());
        po.setActualCount(entity.getActualCount());
        po.setContent(entity.getContent());
        po.setSummary(entity.getSummary());
        po.setAddress(entity.getAddress());
        po.setExpectedIncome(entity.getExpectedIncome());
        po.setActualIncome(entity.getActualIncome());
        po.setParticipants(entity.getParticipants());
        po.setSummaryBy(entity.getSummaryBy());
        po.setSummaryByName(entity.getSummaryByName());
        po.setSummaryTime(entity.getSummaryTime());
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
