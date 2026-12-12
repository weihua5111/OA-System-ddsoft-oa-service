package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.infrastructure.persistence.FeCrmOpportunityPO;

/**
 * FeCrmOpportunity 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在 infrastructure 侧，领域实体保持纯 POJO。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 *
 * <p>jsonb 列（products / team）在两侧都是文本，原样搬运即可，
 * 序列化与反序列化由出参序列化器和持久化层的类型处理器分别负责。
 */
public final class FeCrmOpportunityConverter {

    private FeCrmOpportunityConverter() {
    }

    public static FeCrmOpportunity toDomain(FeCrmOpportunityPO po) {
        if (po == null) {
            return null;
        }
        FeCrmOpportunity entity = new FeCrmOpportunity();
        entity.setId(po.getId());
        entity.setOppNo(po.getOppNo());
        entity.setOppName(po.getOppName());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setContactId(po.getContactId());
        entity.setContactName(po.getContactName());
        entity.setAmount(po.getAmount());
        entity.setStage(po.getStage());
        entity.setProbability(po.getProbability());
        entity.setStatus(po.getStatus());
        entity.setProducts(po.getProducts());
        entity.setExpectedCloseDate(po.getExpectedCloseDate());
        entity.setActualCloseDate(po.getActualCloseDate());
        entity.setLossReason(po.getLossReason());
        entity.setSource(po.getSource());
        entity.setCategory(po.getCategory());
        entity.setOppType(po.getOppType());
        entity.setLastFollowupTime(po.getLastFollowupTime());
        entity.setNextFollowupTime(po.getNextFollowupTime());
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

    public static FeCrmOpportunityPO toPO(FeCrmOpportunity entity) {
        if (entity == null) {
            return null;
        }
        FeCrmOpportunityPO po = new FeCrmOpportunityPO();
        po.setId(entity.getId());
        po.setOppNo(entity.getOppNo());
        po.setOppName(entity.getOppName());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setContactId(entity.getContactId());
        po.setContactName(entity.getContactName());
        po.setAmount(entity.getAmount());
        po.setStage(entity.getStage());
        po.setProbability(entity.getProbability());
        po.setStatus(entity.getStatus());
        po.setProducts(entity.getProducts());
        po.setExpectedCloseDate(entity.getExpectedCloseDate());
        po.setActualCloseDate(entity.getActualCloseDate());
        po.setLossReason(entity.getLossReason());
        po.setSource(entity.getSource());
        po.setCategory(entity.getCategory());
        po.setOppType(entity.getOppType());
        po.setLastFollowupTime(entity.getLastFollowupTime());
        po.setNextFollowupTime(entity.getNextFollowupTime());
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
