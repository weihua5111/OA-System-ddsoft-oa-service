package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerJointSolution;
import org.flowengine.partner.infrastructure.persistence.FePartnerJointSolutionPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerJointSolution 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：createdAt 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.100.9）。
 */
public final class FePartnerJointSolutionConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerJointSolutionConverter() {
    }

    public static FePartnerJointSolution toDomain(FePartnerJointSolutionPO po) {
        if (po == null) {
            return null;
        }
        FePartnerJointSolution entity = new FePartnerJointSolution();
        entity.setId(po.getId());
        entity.setSolNo(po.getSolNo());
        entity.setTitle(po.getTitle());
        entity.setOppId(po.getOppId());
        entity.setPartnerId(po.getPartnerId());
        entity.setStatus(po.getStatus());
        entity.setOurShare(po.getOurShare());
        entity.setPartnerShare(po.getPartnerShare());
        entity.setAmount(po.getAmount());
        entity.setSubmittedBy(po.getSubmittedBy());
        entity.setReviewedBy(po.getReviewedBy());
        entity.setReviewNote(po.getReviewNote());
        entity.setCreatedAt(po.getCreatedAt() == null ? null : po.getCreatedAt().format(DATE));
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

    public static FePartnerJointSolutionPO toPO(FePartnerJointSolution entity) {
        if (entity == null) {
            return null;
        }
        FePartnerJointSolutionPO po = new FePartnerJointSolutionPO();
        po.setId(entity.getId());
        po.setSolNo(entity.getSolNo());
        po.setTitle(entity.getTitle());
        po.setOppId(entity.getOppId());
        po.setPartnerId(entity.getPartnerId());
        po.setStatus(entity.getStatus());
        po.setOurShare(entity.getOurShare());
        po.setPartnerShare(entity.getPartnerShare());
        po.setAmount(entity.getAmount());
        po.setSubmittedBy(entity.getSubmittedBy());
        po.setReviewedBy(entity.getReviewedBy());
        po.setReviewNote(entity.getReviewNote());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "创建日期"));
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