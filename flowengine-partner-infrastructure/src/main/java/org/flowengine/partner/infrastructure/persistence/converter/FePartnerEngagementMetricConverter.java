package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.infrastructure.persistence.FePartnerEngagementMetricPO;

/**
 * 20261116-chenweihua
 * FePartnerEngagementMetric 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 无日期业务字段（period 是自由文本期间），数值字段原样映射。
 */
public final class FePartnerEngagementMetricConverter {

    private FePartnerEngagementMetricConverter() {
    }

    public static FePartnerEngagementMetric toDomain(FePartnerEngagementMetricPO po) {
        if (po == null) {
            return null;
        }
        FePartnerEngagementMetric entity = new FePartnerEngagementMetric();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setLoginDays(po.getLoginDays());
        entity.setProfileCompleteness(po.getProfileCompleteness());
        entity.setTrainingCompletion(po.getTrainingCompletion());
        entity.setAssetDownload(po.getAssetDownload());
        entity.setResponseHours(po.getResponseHours());
        entity.setActiveScore(po.getActiveScore());
        entity.setLevel(po.getLevel());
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

    public static FePartnerEngagementMetricPO toPO(FePartnerEngagementMetric entity) {
        if (entity == null) {
            return null;
        }
        FePartnerEngagementMetricPO po = new FePartnerEngagementMetricPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setLoginDays(entity.getLoginDays());
        po.setProfileCompleteness(entity.getProfileCompleteness());
        po.setTrainingCompletion(entity.getTrainingCompletion());
        po.setAssetDownload(entity.getAssetDownload());
        po.setResponseHours(entity.getResponseHours());
        po.setActiveScore(entity.getActiveScore());
        po.setLevel(entity.getLevel());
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
