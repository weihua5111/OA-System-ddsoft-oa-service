package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.infrastructure.persistence.FePartnerRfqPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerRfq 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期口径在边界显式转换：契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库；
 * 格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerRfqConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerRfqConverter() {
    }

    public static FePartnerRfq toDomain(FePartnerRfqPO po) {
        if (po == null) {
            return null;
        }
        FePartnerRfq entity = new FePartnerRfq();
        entity.setId(po.getId());
        entity.setRfqNo(po.getRfqNo());
        entity.setTitle(po.getTitle());
        entity.setCategory(po.getCategory());
        entity.setItems(po.getItems());
        entity.setStatus(po.getStatus());
        entity.setStrategy(po.getStrategy());
        entity.setInvitedCount(po.getInvitedCount());
        entity.setDeadline(po.getDeadline() == null ? null : po.getDeadline().format(DATE));
        entity.setCreatedAt(po.getCreatedAt());
        entity.setBuyer(po.getBuyer());
        entity.setEstAmount(po.getEstAmount());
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

    public static FePartnerRfqPO toPO(FePartnerRfq entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRfqPO po = new FePartnerRfqPO();
        po.setId(entity.getId());
        po.setRfqNo(entity.getRfqNo());
        po.setTitle(entity.getTitle());
        po.setCategory(entity.getCategory());
        po.setItems(entity.getItems());
        po.setStatus(entity.getStatus());
        po.setStrategy(entity.getStrategy());
        po.setInvitedCount(entity.getInvitedCount());
        po.setDeadline(parseDate(entity.getDeadline(), "报价截止日期"));
        po.setCreatedAt(entity.getCreatedAt());
        po.setBuyer(entity.getBuyer());
        po.setEstAmount(entity.getEstAmount());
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