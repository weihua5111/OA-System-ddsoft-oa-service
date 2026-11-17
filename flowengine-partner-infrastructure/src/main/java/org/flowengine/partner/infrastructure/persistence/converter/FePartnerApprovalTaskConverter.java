package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.infrastructure.persistence.FePartnerApprovalTaskPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerApprovalTask 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * submittedAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库；amount BigDecimal 透传。
 * trail 对象数组 JSON text 透传 String（出参 JsonTextSerializer 还原数组，服务层 readTrail/appendTrail 解析）。
 * 附录 A.100.20 未列 version ⇒ 不映射 version；slaResult 后端派生 transient（PO 无列）⇒ 不映射。
 */
public final class FePartnerApprovalTaskConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerApprovalTaskConverter() {
    }

    public static FePartnerApprovalTask toDomain(FePartnerApprovalTaskPO po) {
        if (po == null) {
            return null;
        }
        FePartnerApprovalTask entity = new FePartnerApprovalTask();
        entity.setId(po.getId());
        entity.setBizNo(po.getBizNo());
        entity.setSource(po.getSource());
        entity.setPartnerId(po.getPartnerId());
        entity.setTitle(po.getTitle());
        entity.setAmount(po.getAmount());
        entity.setSubmitter(po.getSubmitter());
        entity.setSubmittedAt(formatDate(po.getSubmittedAt()));
        entity.setCurrentNode(po.getCurrentNode());
        entity.setStatus(po.getStatus());
        entity.setDelegateTo(po.getDelegateTo());
        entity.setTrail(po.getTrail());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerApprovalTaskPO toPO(FePartnerApprovalTask entity) {
        if (entity == null) {
            return null;
        }
        FePartnerApprovalTaskPO po = new FePartnerApprovalTaskPO();
        po.setId(entity.getId());
        po.setBizNo(entity.getBizNo());
        po.setSource(entity.getSource());
        po.setPartnerId(entity.getPartnerId());
        po.setTitle(entity.getTitle());
        po.setAmount(entity.getAmount());
        po.setSubmitter(entity.getSubmitter());
        po.setSubmittedAt(parseDate(entity.getSubmittedAt(), "提交日期"));
        po.setCurrentNode(entity.getCurrentNode());
        po.setStatus(entity.getStatus());
        po.setDelegateTo(entity.getDelegateTo());
        po.setTrail(entity.getTrail());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE);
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
