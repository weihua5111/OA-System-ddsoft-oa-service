package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.flowengine.partner.infrastructure.persistence.FePartnerKnowledgePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerKnowledge 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * updatedAt 契约 yyyy-MM-dd（demo 种子日期粒度），实体 String 承接，PO LocalDate 落库。
 * 派生字段（usageCount/hot）不落库，不参与映射。
 */
public final class FePartnerKnowledgeConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerKnowledgeConverter() {
    }

    public static FePartnerKnowledge toDomain(FePartnerKnowledgePO po) {
        if (po == null) {
            return null;
        }
        FePartnerKnowledge entity = new FePartnerKnowledge();
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setTitle(po.getTitle());
        entity.setCategory(po.getCategory());
        entity.setSummary(po.getSummary());
        entity.setUpdatedAt(po.getUpdatedAt() == null ? null : po.getUpdatedAt().format(DATE));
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

    public static FePartnerKnowledgePO toPO(FePartnerKnowledge entity) {
        if (entity == null) {
            return null;
        }
        FePartnerKnowledgePO po = new FePartnerKnowledgePO();
        po.setId(entity.getId());
        po.setCode(entity.getCode());
        po.setTitle(entity.getTitle());
        po.setCategory(entity.getCategory());
        po.setSummary(entity.getSummary());
        po.setUpdatedAt(parseDate(entity.getUpdatedAt(), "维护日期"));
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