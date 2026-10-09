package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.infrastructure.persistence.FeRsvDispatchRulePO;

/**
 * 20261009-chenweihua
 * FeRsvDispatchRule 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvDispatchRuleConverter {

    private FeRsvDispatchRuleConverter() {
    }

    public static FeRsvDispatchRule toDomain(FeRsvDispatchRulePO po) {
        if (po == null) {
            return null;
        }
        FeRsvDispatchRule entity = new FeRsvDispatchRule();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setName(po.getName());
        entity.setMode(po.getMode());
        entity.setStrategy(po.getStrategy());
        entity.setMatchTags(po.getMatchTags());
        entity.setFixedResourceId(po.getFixedResourceId());
        entity.setRuleChain(po.getRuleChain());
        entity.setMaxDailyPerResource(po.getMaxDailyPerResource());
        entity.setTimeoutMin(po.getTimeoutMin());
        entity.setDeferTimes(po.getDeferTimes());
        entity.setClaimPoolEnabled(po.getClaimPoolEnabled());
        entity.setClaimQualifyRule(po.getClaimQualifyRule());
        entity.setClaimMinutes(po.getClaimMinutes());
        entity.setClaimMaxPerPerson(po.getClaimMaxPerPerson());
        entity.setClaimReleaseMode(po.getClaimReleaseMode());
        entity.setFallbackMode(po.getFallbackMode());
        entity.setCursorValue(po.getCursorValue());
        entity.setEnabled(po.getEnabled());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvDispatchRulePO toPO(FeRsvDispatchRule entity) {
        if (entity == null) {
            return null;
        }
        FeRsvDispatchRulePO po = new FeRsvDispatchRulePO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setName(entity.getName());
        po.setMode(entity.getMode());
        po.setStrategy(entity.getStrategy());
        po.setMatchTags(entity.getMatchTags());
        po.setFixedResourceId(entity.getFixedResourceId());
        po.setRuleChain(entity.getRuleChain());
        po.setMaxDailyPerResource(entity.getMaxDailyPerResource());
        po.setTimeoutMin(entity.getTimeoutMin());
        po.setDeferTimes(entity.getDeferTimes());
        po.setClaimPoolEnabled(entity.getClaimPoolEnabled());
        po.setClaimQualifyRule(entity.getClaimQualifyRule());
        po.setClaimMinutes(entity.getClaimMinutes());
        po.setClaimMaxPerPerson(entity.getClaimMaxPerPerson());
        po.setClaimReleaseMode(entity.getClaimReleaseMode());
        po.setFallbackMode(entity.getFallbackMode());
        po.setCursorValue(entity.getCursorValue());
        po.setEnabled(entity.getEnabled());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
