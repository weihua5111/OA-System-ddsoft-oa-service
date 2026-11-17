package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.infrastructure.persistence.FePartnerMarketingCampaignPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerMarketingCampaign 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：startDate/endDate 边界显式转换（date 列）；owner 业务负责人列直映。
 */
public final class FePartnerMarketingCampaignConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerMarketingCampaignConverter() {
    }

    public static FePartnerMarketingCampaign toDomain(FePartnerMarketingCampaignPO po) {
        if (po == null) {
            return null;
        }
        FePartnerMarketingCampaign entity = new FePartnerMarketingCampaign();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setPartnerId(po.getPartnerId());
        entity.setType(po.getType());
        entity.setBudget(po.getBudget());
        entity.setUsedAmount(po.getUsedAmount());
        entity.setStatus(po.getStatus());
        entity.setStartDate(po.getStartDate() == null ? null : po.getStartDate().format(DATE));
        entity.setEndDate(po.getEndDate() == null ? null : po.getEndDate().format(DATE));
        entity.setLeads(po.getLeads());
        entity.setConversion(po.getConversion());
        entity.setOwner(po.getOwner());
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

    public static FePartnerMarketingCampaignPO toPO(FePartnerMarketingCampaign entity) {
        if (entity == null) {
            return null;
        }
        FePartnerMarketingCampaignPO po = new FePartnerMarketingCampaignPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setPartnerId(entity.getPartnerId());
        po.setType(entity.getType());
        po.setBudget(entity.getBudget());
        po.setUsedAmount(entity.getUsedAmount());
        po.setStatus(entity.getStatus());
        po.setStartDate(parseDate(entity.getStartDate(), "活动开始日期"));
        po.setEndDate(parseDate(entity.getEndDate(), "活动结束日期"));
        po.setLeads(entity.getLeads());
        po.setConversion(entity.getConversion());
        po.setOwner(entity.getOwner());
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

    private static LocalDate parseDate(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}
