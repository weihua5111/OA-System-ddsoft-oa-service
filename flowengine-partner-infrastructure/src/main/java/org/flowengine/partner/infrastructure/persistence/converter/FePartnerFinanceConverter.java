package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.flowengine.partner.infrastructure.persistence.FePartnerFinancePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerFinance 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * reportDate 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 * 派生字段（debtRatio/profitMargin/level/score/issues/advice）不落库 ⇒ 不映射，由服务层填充。
 * 附录 A.100.23 未列 version ⇒ 不映射 version；金额 BigDecimal 透传。
 */
public final class FePartnerFinanceConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerFinanceConverter() {
    }

    public static FePartnerFinance toDomain(FePartnerFinancePO po) {
        if (po == null) {
            return null;
        }
        FePartnerFinance entity = new FePartnerFinance();
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setTotalAssets(po.getTotalAssets());
        entity.setTotalLiabilities(po.getTotalLiabilities());
        entity.setOperatingCashFlow(po.getOperatingCashFlow());
        entity.setRevenue(po.getRevenue());
        entity.setNetProfit(po.getNetProfit());
        entity.setAuditOpinion(po.getAuditOpinion());
        entity.setAuditor(po.getAuditor());
        entity.setReportDate(formatDate(po.getReportDate()));
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerFinancePO toPO(FePartnerFinance entity) {
        if (entity == null) {
            return null;
        }
        FePartnerFinancePO po = new FePartnerFinancePO();
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setTotalAssets(entity.getTotalAssets());
        po.setTotalLiabilities(entity.getTotalLiabilities());
        po.setOperatingCashFlow(entity.getOperatingCashFlow());
        po.setRevenue(entity.getRevenue());
        po.setNetProfit(entity.getNetProfit());
        po.setAuditOpinion(entity.getAuditOpinion());
        po.setAuditor(entity.getAuditor());
        po.setReportDate(parseDate(entity.getReportDate(), "报告出具日"));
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