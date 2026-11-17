package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.infrastructure.persistence.FePartnerTrainingPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerTraining 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：对外字段 date ↔ training_date 列显式转换（避 SQL 关键字，A.30）。
 */
public final class FePartnerTrainingConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerTrainingConverter() {
    }

    public static FePartnerTraining toDomain(FePartnerTrainingPO po) {
        if (po == null) {
            return null;
        }
        FePartnerTraining entity = new FePartnerTraining();
        entity.setId(po.getId());
        entity.setPartner(po.getPartner());
        entity.setCourse(po.getCourse());
        entity.setScore(po.getScore());
        entity.setCertified(po.getCertified());
        entity.setDate(po.getTrainingDate() == null ? null : po.getTrainingDate().format(DATE));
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

    public static FePartnerTrainingPO toPO(FePartnerTraining entity) {
        if (entity == null) {
            return null;
        }
        FePartnerTrainingPO po = new FePartnerTrainingPO();
        po.setId(entity.getId());
        po.setPartner(entity.getPartner());
        po.setCourse(entity.getCourse());
        po.setScore(entity.getScore());
        po.setCertified(entity.getCertified());
        po.setTrainingDate(parseDate(entity.getDate(), "培训日期"));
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