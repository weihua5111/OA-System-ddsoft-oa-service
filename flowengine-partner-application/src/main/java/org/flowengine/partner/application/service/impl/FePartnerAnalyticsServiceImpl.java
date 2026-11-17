package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.dto.PartnerAnalyticsDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationGroupDTO;
import org.flowengine.partner.application.dto.PartnerPeerBenchmarkDTO;
import org.flowengine.partner.application.service.FePartnerAnalyticsService;
import org.flowengine.partner.application.support.PartnerAnalyticsCalc;
import org.flowengine.partner.application.support.PartnerFinanceCalc;
import org.flowengine.partner.application.support.ScorecardCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContribution;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerScorecard;
import org.flowengine.partner.domain.enums.PartnerReviewStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerContributionRepository;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.domain.repository.FePartnerFinanceRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerScorecardRepository;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 伙伴 360 分析应用服务实现（契约 05 卷 §5.10 专项族 analytics / 附录 A.100.24，真源 demo/analytics.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。派生投影非持久化，无增删改、无 version。
 * 跨域批量加载（每表一次查询，禁止 N+1）：贡献快照为行键，主档（简称/角色/风险分/状态）、记分卡加权总分、
 * 互动 activeScore、财务健康度（fillHealth）、逾期复审数装成 Map 传入 {@link PartnerAnalyticsCalc} 合成。
 * 记分卡端口无 selectByPartnerIds，用 selectPage(1,500) 全量加载后 readScoreMap + ScorecardCalc.weightedTotal 算总分
 * （仓储不填 total）；同伙伴多卡取首条（demo pdb.cards.find 逐字，putIfAbsent）。</p>
 *
 * <p>concentrationRisk 按附录语义实算（§5.13 裁决）：先 buildList，再 concentrationGroups 求出任一角色占比&gt;0.3
 * 的伙伴集合回填。list 按 contribution 降序内存分页；concentration/peer 复用同一装配上下文。</p>
 */
@Slf4j
@Service("partnerAnalyticsService")
@RequiredArgsConstructor
public class FePartnerAnalyticsServiceImpl implements FePartnerAnalyticsService {

    private final FePartnerContributionRepository contributionRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerScorecardRepository scorecardRepository;
    private final FePartnerEngagementMetricRepository engagementMetricRepository;
    private final FePartnerReviewPlanRepository reviewPlanRepository;
    private final FePartnerFinanceRepository financeRepository;

    /** 五维数值 JSON 解析器（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    /** 记分卡全量加载页大小（演示伙伴 24 家，500 足够；端口无批量按伙伴查） */
    private static final int SCORECARD_LOAD_SIZE = 500;

    @Override
    public PageResult<PartnerAnalyticsDTO> pageAnalytics(int pageNum, int pageSize) {
        int num = pageNum <= 0 ? 1 : pageNum;
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        List<PartnerAnalyticsDTO> all = loadContext().list();
        int total = all.size();
        int from = Math.min((num - 1) * size, total);
        int to = Math.min(from + size, total);
        return PageResult.of(new ArrayList<>(all.subList(from, to)), total, num, size);
    }

    @Override
    public List<PartnerConcentrationGroupDTO> concentration() {
        AnalyticsContext ctx = loadContext();
        return PartnerAnalyticsCalc.concentrationGroups(ctx.list(), ctx.rolesMap());
    }

    @Override
    public PartnerPeerBenchmarkDTO peer(Long partnerId) {
        AnalyticsContext ctx = loadContext();
        return PartnerAnalyticsCalc.peerBenchmarkOf(partnerId, ctx.list(), ctx.rolesMap());
    }

    // ==================== 跨域装配 ====================

    /** 批量加载六域数据 → 合成分析列表（含 concentrationRisk 回填）+ 角色映射，供三个端点复用 */
    private AnalyticsContext loadContext() {
        List<FePartnerContribution> contributions = contributionRepository.selectByPartnerIds(null);
        if (contributions == null || contributions.isEmpty()) {
            return new AnalyticsContext(new ArrayList<>(), new LinkedHashMap<>());
        }
        List<Long> ids = new ArrayList<>();
        for (FePartnerContribution c : contributions) {
            ids.add(c.getPartnerId());
        }
        Map<Long, FePartner> masterMap = new LinkedHashMap<>();
        Map<Long, List<String>> rolesMap = new LinkedHashMap<>();
        for (FePartner p : partnerRepository.selectByIds(ids)) {
            masterMap.put(p.getId(), p);
            rolesMap.put(p.getId(), PartnerAnalyticsCalc.readRoles(p.getRoles()));
        }
        Map<Long, BigDecimal> scorecardTotalMap = new LinkedHashMap<>();
        for (FePartnerScorecard card : scorecardRepository.selectPage(1, SCORECARD_LOAD_SIZE).getRows()) {
            BigDecimal total = ScorecardCalc.weightedTotal(readScoreMap(card.getScores()), readScoreMap(card.getWeights()));
            scorecardTotalMap.putIfAbsent(card.getPartnerId(), total);
        }
        Map<Long, BigDecimal> engagementMap = new LinkedHashMap<>();
        for (FePartnerEngagementMetric m : engagementMetricRepository.selectByPartnerIds(null)) {
            engagementMap.putIfAbsent(m.getPartnerId(), m.getActiveScore());
        }
        Map<Long, FePartnerFinance> financeMap = new LinkedHashMap<>();
        for (FePartnerFinance f : financeRepository.selectByPartnerIds(null)) {
            PartnerFinanceCalc.fillHealth(f);
            financeMap.putIfAbsent(f.getPartnerId(), f);
        }
        Map<Long, Integer> overdueCountMap = new LinkedHashMap<>();
        for (FePartnerReviewPlan plan : reviewPlanRepository.selectByPartnerIds(null)) {
            if (PartnerReviewStatusEnum.OVERDUE.getCode().equals(plan.getStatus())) {
                overdueCountMap.merge(plan.getPartnerId(), 1, Integer::sum);
            }
        }
        List<PartnerAnalyticsDTO> list = PartnerAnalyticsCalc.buildList(
                contributions, masterMap, scorecardTotalMap, engagementMap, financeMap, overdueCountMap);
        List<PartnerConcentrationGroupDTO> groups = PartnerAnalyticsCalc.concentrationGroups(list, rolesMap);
        Set<Long> riskIds = PartnerAnalyticsCalc.concentrationRiskIds(groups);
        for (PartnerAnalyticsDTO dto : list) {
            dto.setConcentrationRisk(riskIds.contains(dto.getPartnerId()));
        }
        return new AnalyticsContext(list, rolesMap);
    }

    /** 解析五维数值 JSON；空/非法按空 Map 兜底并留 warn（与记分卡服务 readScoreMap 同口径） */
    private Map<String, BigDecimal> readScoreMap(String json) {
        if (StringUtils.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, BigDecimal> map = JSON.readValue(json, new TypeReference<Map<String, BigDecimal>>() {
            });
            return map == null ? new LinkedHashMap<>() : map;
        } catch (Exception e) {
            log.warn("[伙伴·分析] 记分卡五维数值 JSON 解析失败，按空处理：{}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /** 装配上下文：分析列表（已排序、已回填 concentrationRisk）+ 角色映射 */
    private record AnalyticsContext(List<PartnerAnalyticsDTO> list, Map<Long, List<String>> rolesMap) {
    }
}