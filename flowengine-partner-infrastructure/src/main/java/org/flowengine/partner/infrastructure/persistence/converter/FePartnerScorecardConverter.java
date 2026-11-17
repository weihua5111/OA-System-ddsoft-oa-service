package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerScorecard;
import org.flowengine.partner.infrastructure.persistence.FePartnerScorecardPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerScorecard 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * scoredAt/reviewedAt/publishedAt 契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库；
 * weights/scores/prevScores/logs 是 text JSON 文本，原样映射（形状校验在应用层）。
 * 派生字段（total/grade/trend/dimTrends/weightIssue/scored）不落库，不参与映射。
 */
public final class FePartnerScorecardConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerScorecardConverter() {
    }

    public static FePartnerScorecard toDomain(FePartnerScorecardPO po) {
        if (po == null) {
            return null;
        }
        FePartnerScorecard entity = new FePartnerScorecard();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setPrevPeriod(po.getPrevPeriod());
        entity.setStatus(po.getStatus());
        entity.setWeights(po.getWeights());
        entity.setScores(po.getScores());
        entity.setPrevScores(po.getPrevScores());
        entity.setScorer(po.getScorer());
        entity.setScoredAt(po.getScoredAt() == null ? null : po.getScoredAt().format(DATE));
        entity.setScoreOpinion(po.getScoreOpinion());
        entity.setReviewer(po.getReviewer());
        entity.setReviewedAt(po.getReviewedAt() == null ? null : po.getReviewedAt().format(DATE));
        entity.setReviewOpinion(po.getReviewOpinion());
        entity.setPublisher(po.getPublisher());
        entity.setPublishedAt(po.getPublishedAt() == null ? null : po.getPublishedAt().format(DATE));
        entity.setPublishOpinion(po.getPublishOpinion());
        entity.setLogs(po.getLogs());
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

    public static FePartnerScorecardPO toPO(FePartnerScorecard entity) {
        if (entity == null) {
            return null;
        }
        FePartnerScorecardPO po = new FePartnerScorecardPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setPrevPeriod(entity.getPrevPeriod());
        po.setStatus(entity.getStatus());
        po.setWeights(entity.getWeights());
        po.setScores(entity.getScores());
        po.setPrevScores(entity.getPrevScores());
        po.setScorer(entity.getScorer());
        po.setScoredAt(parseDate(entity.getScoredAt(), "评分日期"));
        po.setScoreOpinion(entity.getScoreOpinion());
        po.setReviewer(entity.getReviewer());
        po.setReviewedAt(parseDate(entity.getReviewedAt(), "复核日期"));
        po.setReviewOpinion(entity.getReviewOpinion());
        po.setPublisher(entity.getPublisher());
        po.setPublishedAt(parseDate(entity.getPublishedAt(), "发布日期"));
        po.setPublishOpinion(entity.getPublishOpinion());
        po.setLogs(entity.getLogs());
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
