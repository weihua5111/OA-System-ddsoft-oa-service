package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerEngagementMetricCmd;
import org.flowengine.partner.application.service.FePartnerEngagementMetricService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.enums.PartnerEngagementLevelEnum;
import org.flowengine.partner.domain.query.FePartnerEngagementMetricQuery;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴参与度指标应用服务（契约 01 卷资源 engagementMetric，owner 档子资源）。
 * 20261116-chenweihua：只注入 Repository 端口（参与度端口 + 主档端口）。
 *
 * <p><b>activeScore / level 是可编辑字段</b>（PvEngagementTable 表单显式传值）：
 * create 缺省按种子公式算 activeScore = min(100, round(loginDays*1.6 + profileCompleteness*0.2
 * + trainingCompletion*0.25 + assetDownload*0.2 − responseHours*0.15))（demo 逐字，不下限 clamp），
 * level 缺省按 engagementLevelOf（阈值 80/62/45）；显式 activeScore 校验 0~100。
 * update 不强制重算（忠实 demo saveEngagement 的 Object.assign），传什么存什么。
 *
 * <p>每伙伴每期间至多一条（部分唯一索引 uk_partner_engagement_period 兜底，冲突先翻译成中文文案）。
 */
@Slf4j
@Service("partnerEngagementMetricService")
@RequiredArgsConstructor
public class FePartnerEngagementMetricServiceImpl implements FePartnerEngagementMetricService {

    private final FePartnerEngagementMetricRepository engagementMetricRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "参与度指标不存在或已删除";

    @Override
    public PageResult<FePartnerEngagementMetric> page(int pageNum, int pageSize, FePartnerEngagementMetricQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerEngagementMetricQuery effective = query == null ? new FePartnerEngagementMetricQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return engagementMetricRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerEngagementMetric detail(Long id) {
        FePartnerEngagementMetric exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerEngagementMetricCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("参与度指标信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getPeriod())) {
            throw new ServiceException("统计期间不能为空");
        }
        assertParentScope(cmd.getPartnerId());
        assertPeriodUnique(cmd.getPartnerId(), cmd.getPeriod().trim(), null);

        FePartnerEngagementMetric entity = new FePartnerEngagementMetric();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setLoginDays(cmd.getLoginDays() == null ? 0 : cmd.getLoginDays());
        entity.setProfileCompleteness(cmd.getProfileCompleteness() == null
                ? BigDecimal.ZERO : cmd.getProfileCompleteness());
        entity.setTrainingCompletion(cmd.getTrainingCompletion() == null
                ? BigDecimal.ZERO : cmd.getTrainingCompletion());
        entity.setAssetDownload(cmd.getAssetDownload() == null ? 0 : cmd.getAssetDownload());
        entity.setResponseHours(cmd.getResponseHours() == null ? BigDecimal.ZERO : cmd.getResponseHours());
        if (cmd.getActiveScore() == null) {
            entity.setActiveScore(BigDecimal.valueOf(seedActiveScore(entity)));
        } else {
            validateActiveScore(cmd.getActiveScore());
            entity.setActiveScore(cmd.getActiveScore());
        }
        if (StringUtils.isBlank(cmd.getLevel())) {
            entity.setLevel(PartnerEngagementLevelEnum.levelOf(entity.getActiveScore().doubleValue()));
        } else {
            validateLevel(cmd.getLevel());
            entity.setLevel(cmd.getLevel());
        }
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return engagementMetricRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerEngagementMetricCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("参与度指标 id 不能为空");
        }
        FePartnerEngagementMetric exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertParentScope(exist.getPartnerId());
        // 不强制重算（忠实 demo saveEngagement）：传什么存什么，仅校验取值合法性
        validateActiveScore(cmd.getActiveScore());
        validateLevel(cmd.getLevel());
        if (StringUtils.isNotBlank(cmd.getPeriod()) && !cmd.getPeriod().trim().equals(exist.getPeriod())) {
            assertPeriodUnique(exist.getPartnerId(), cmd.getPeriod().trim(), exist.getId());
            exist.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getLoginDays() != null) {
            exist.setLoginDays(cmd.getLoginDays());
        }
        if (cmd.getProfileCompleteness() != null) {
            exist.setProfileCompleteness(cmd.getProfileCompleteness());
        }
        if (cmd.getTrainingCompletion() != null) {
            exist.setTrainingCompletion(cmd.getTrainingCompletion());
        }
        if (cmd.getAssetDownload() != null) {
            exist.setAssetDownload(cmd.getAssetDownload());
        }
        if (cmd.getResponseHours() != null) {
            exist.setResponseHours(cmd.getResponseHours());
        }
        if (cmd.getActiveScore() != null) {
            exist.setActiveScore(cmd.getActiveScore());
        }
        if (StringUtils.isNotBlank(cmd.getLevel())) {
            exist.setLevel(cmd.getLevel());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (engagementMetricRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的参与度指标");
        }
        for (Long id : ids) {
            FePartnerEngagementMetric exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        engagementMetricRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerEngagementMetric requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("参与度指标 id 不能为空");
        }
        FePartnerEngagementMetric exist = engagementMetricRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    /** 每伙伴每期间至多一条（excludeId 改自身时排除自己） */
    private void assertPeriodUnique(Long partnerId, String period, Long excludeId) {
        boolean duplicated = engagementMetricRepository.selectByPartnerIds(List.of(partnerId)).stream()
                .anyMatch(e -> e != null && period.equals(e.getPeriod())
                        && (excludeId == null || !excludeId.equals(e.getId())));
        if (duplicated) {
            throw new ServiceException("该伙伴本期间已有参与度记录，请直接修改");
        }
    }

    /**
     * 种子公式（demo 逐字）：min(100, round(loginDays*1.6 + profileCompleteness*0.2
     * + trainingCompletion*0.25 + assetDownload*0.2 − responseHours*0.15))。
     * 注意 demo 只做上限 min(100)，不做下限 clamp —— 响应时长极长时可为负，忠实保留。
     */
    private long seedActiveScore(FePartnerEngagementMetric entity) {
        double raw = entity.getLoginDays() * 1.6
                + entity.getProfileCompleteness().doubleValue() * 0.2
                + entity.getTrainingCompletion().doubleValue() * 0.25
                + entity.getAssetDownload() * 0.2
                - entity.getResponseHours().doubleValue() * 0.15;
        return Math.min(100, Math.round(raw));
    }

    private void validateActiveScore(BigDecimal activeScore) {
        if (activeScore != null && (activeScore.compareTo(BigDecimal.ZERO) < 0
                || activeScore.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new ServiceException("参与度总分须在 0-100 之间");
        }
    }

    private void validateLevel(String level) {
        if (StringUtils.isNotBlank(level) && !PartnerEngagementLevelEnum.isValid(level)) {
            throw new ServiceException("健康度等级取值非法：" + level);
        }
    }
}