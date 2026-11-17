package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerScorecardCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardPublishCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardReviewCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardScoringCmd;
import org.flowengine.partner.application.service.FePartnerScorecardService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.ScorecardCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerScorecard;
import org.flowengine.partner.domain.entity.PartnerScorecardLog;
import org.flowengine.partner.domain.entity.PartnerScorecardTrend;
import org.flowengine.partner.domain.enums.PartnerScorecardDimensionEnum;
import org.flowengine.partner.domain.enums.PartnerScorecardStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerScorecardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 绩效记分卡应用服务（契约 05 卷 §5.3 专项族 performance）。
 * 20261116-chenweihua：只注入 Repository 端口（记分卡端口 + 主档端口）。
 *
 * <p>create 强制 status=scoring / 默认权重 / 五维零分 / logs=[]（demo createScorecard 逐字）；
 * scoring 守卫序 状态 → 权重合计 → 每维得分（契约 §5.3），通过后置 reviewing；
 * review 复核人 ≠ 评分人，打回回 scoring 并清空复核留痕（成功响应+打回文案）；
 * publish 前置 reviewedAt 非空，成功文案带后端判定的绩效等级。
 *
 * <p>无归属列、不做 owner 收敛：评估流转天然跨部门（demo 种子评分人渠道部、复核人总监），
 * 契约 §5.3 未要求归属裁剪（§5.13）。派生字段 total/grade/trend/dimTrends/weightIssue/scored
 * 由 {@link ScorecardCalc} 按 demo 同套阈值计算，page 出参填充，不落库。
 */
@Slf4j
@Service("partnerScorecardService")
@RequiredArgsConstructor
public class FePartnerScorecardServiceImpl implements FePartnerScorecardService {

    private final FePartnerScorecardRepository scorecardRepository;
    private final FePartnerRepository partnerRepository;

    /** JSON 文本的序列化器（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String EMPTY_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "记分卡不存在或已删除";
    private static final BigDecimal SCORE_MAX = new BigDecimal("100");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerScorecard> page(int pageNum, int pageSize) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        PageResult<FePartnerScorecard> result = scorecardRepository.selectPage(num, size);
        result.getRows().forEach(this::fillDerived);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerScorecardCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("记分卡信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择评估伙伴");
        }
        FePartner partner = partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("评估伙伴不存在于伙伴主档");
        }
        if (StringUtils.isBlank(cmd.getPeriod())) {
            throw new ServiceException("请填写评估周期");
        }
        FePartnerScorecard entity = new FePartnerScorecard()
                .setPartnerId(cmd.getPartnerId())
                .setPeriod(cmd.getPeriod().trim())
                .setStatus(PartnerScorecardStatusEnum.SCORING.getCode())
                .setWeights(JSON.writeValueAsString(ScorecardCalc.defaultWeights()))
                .setScores(JSON.writeValueAsString(ScorecardCalc.zeroScores()))
                .setPrevScores(JSON.writeValueAsString(ScorecardCalc.zeroScores()))
                .setLogs(EMPTY_ARRAY)
                .setVersion(1);
        stampCreate(entity);
        return scorecardRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String scoring(PartnerScorecardScoringCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("记分卡 id 不能为空");
        }
        FePartnerScorecard card = requireCard(cmd.getId());
        if (!PartnerScorecardStatusEnum.SCORING.getCode().equals(card.getStatus())) {
            throw new ServiceException("当前状态「" + PartnerScorecardStatusEnum.labelOf(card.getStatus()) + "」不可提交评分");
        }
        String weightIssue = ScorecardCalc.validateWeights(cmd.getWeights());
        if (weightIssue != null) {
            throw new ServiceException(weightIssue);
        }
        for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
            BigDecimal value = cmd.getScores() == null ? null : cmd.getScores().get(dim.getCode());
            if (value == null || value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(SCORE_MAX) > 0) {
                throw new ServiceException("请填写有效的「" + dim.getLabel() + "」得分（0-100）");
            }
        }
        String scorer = nvl(PartnerAudit.nickName());
        card.setWeights(JSON.writeValueAsString(cmd.getWeights()));
        card.setScores(JSON.writeValueAsString(cmd.getScores()));
        card.setScorer(scorer);
        card.setScoredAt(today());
        card.setScoreOpinion(nvl(cmd.getOpinion()).trim());
        card.setStatus(PartnerScorecardStatusEnum.REVIEWING.getCode());
        appendLog(card, "scoring", "提交评分", scorer, card.getScoreOpinion());
        stampUpdate(card);
        if (scorecardRepository.update(card) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "评分已提交，记分卡进入待复核";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String review(PartnerScorecardReviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("记分卡 id 不能为空");
        }
        FePartnerScorecard card = requireCard(cmd.getId());
        if (!PartnerScorecardStatusEnum.REVIEWING.getCode().equals(card.getStatus())) {
            throw new ServiceException("当前状态「" + PartnerScorecardStatusEnum.labelOf(card.getStatus()) + "」不可提交复核");
        }
        if (StringUtils.isBlank(cmd.getReviewer())) {
            throw new ServiceException("请填写复核人");
        }
        String reviewer = cmd.getReviewer().trim();
        if (reviewer.equals(nvl(card.getScorer()))) {
            throw new ServiceException("复核人不能与评分人相同（" + card.getScorer() + "），请换一位复核人");
        }
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException("请填写复核意见");
        }
        String opinion = cmd.getOpinion().trim();
        if (!Boolean.TRUE.equals(cmd.getApproved())) {
            card.setStatus(PartnerScorecardStatusEnum.SCORING.getCode());
            card.setReviewer(null);
            card.setReviewedAt(null);
            card.setReviewOpinion(null);
            appendLog(card, "review", "复核打回", reviewer, opinion);
            stampUpdate(card);
            if (scorecardRepository.update(card) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            return "复核未通过，已打回评分环节";
        }
        card.setReviewer(reviewer);
        card.setReviewedAt(today());
        card.setReviewOpinion(opinion);
        appendLog(card, "review", "复核通过", reviewer, opinion);
        stampUpdate(card);
        if (scorecardRepository.update(card) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "复核通过，可继续发布记分卡";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String publish(PartnerScorecardPublishCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("记分卡 id 不能为空");
        }
        FePartnerScorecard card = requireCard(cmd.getId());
        if (!PartnerScorecardStatusEnum.REVIEWING.getCode().equals(card.getStatus())) {
            throw new ServiceException("当前状态「" + PartnerScorecardStatusEnum.labelOf(card.getStatus()) + "」不可发布");
        }
        if (StringUtils.isBlank(card.getReviewedAt())) {
            throw new ServiceException("发布前必须先完成复核，请先提交复核");
        }
        if (StringUtils.isBlank(cmd.getPublisher())) {
            throw new ServiceException("请填写发布人");
        }
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException("请填写发布意见");
        }
        card.setPublisher(cmd.getPublisher().trim());
        card.setPublishedAt(today());
        card.setPublishOpinion(cmd.getOpinion().trim());
        card.setStatus(PartnerScorecardStatusEnum.PUBLISHED.getCode());
        appendLog(card, "publish", "发布记分卡", card.getPublisher(), card.getPublishOpinion());
        stampUpdate(card);
        if (scorecardRepository.update(card) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        BigDecimal total = ScorecardCalc.weightedTotal(readScoreMap(card.getScores()), readScoreMap(card.getWeights()));
        return "记分卡已发布，绩效等级 " + ScorecardCalc.gradeLabel(ScorecardCalc.gradeOf(total));
    }

    // ==================== 派生口径 ====================

    /** 填充派生字段：总分/等级/总分环比/各维度环比/权重异常/是否已评分（阈值见 ScorecardCalc） */
    private void fillDerived(FePartnerScorecard card) {
        Map<String, BigDecimal> weights = readScoreMap(card.getWeights());
        Map<String, BigDecimal> scores = readScoreMap(card.getScores());
        Map<String, BigDecimal> prevScores = readScoreMap(card.getPrevScores());
        BigDecimal total = ScorecardCalc.weightedTotal(scores, weights);
        BigDecimal prevTotal = ScorecardCalc.weightedTotal(prevScores, weights);
        card.setTotal(total);
        card.setGrade(ScorecardCalc.gradeOf(total));
        card.setTrend(ScorecardCalc.trendOf(total, prevTotal));
        Map<String, PartnerScorecardTrend> dimTrends = new LinkedHashMap<>();
        boolean scored = false;
        for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
            BigDecimal cur = scores.getOrDefault(dim.getCode(), BigDecimal.ZERO);
            BigDecimal prev = prevScores.getOrDefault(dim.getCode(), BigDecimal.ZERO);
            dimTrends.put(dim.getCode(), ScorecardCalc.trendOf(cur, prev));
            if (cur.compareTo(BigDecimal.ZERO) > 0) {
                scored = true;
            }
        }
        card.setDimTrends(dimTrends);
        card.setWeightIssue(ScorecardCalc.validateWeights(weights));
        card.setScored(scored);
    }

    // ==================== 内部工具 ====================

    private FePartnerScorecard requireCard(Long id) {
        FePartnerScorecard card = scorecardRepository.selectById(id);
        if (card == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return card;
    }

    /** 解析五维数值 JSON；空/非法按空 Map 兜底并留 warn（与 PartnerJsonText 同口径） */
    private Map<String, BigDecimal> readScoreMap(String json) {
        if (StringUtils.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, BigDecimal> map = JSON.readValue(json, new TypeReference<Map<String, BigDecimal>>() {
            });
            return map == null ? new LinkedHashMap<>() : map;
        } catch (Exception e) {
            log.warn("[伙伴·记分卡] 五维数值 JSON 解析失败，按空处理：{}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /** 解析流转留痕 JSON；空/非法按空列表兜底并留 warn */
    private List<PartnerScorecardLog> readLogs(String json) {
        if (StringUtils.isBlank(json)) {
            return new ArrayList<>();
        }
        try {
            PartnerScorecardLog[] items = JSON.readValue(json, PartnerScorecardLog[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("[伙伴·记分卡] 流转留痕 JSON 解析失败，按空列表处理：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 追加一条流转留痕（at=今天，与 demo addLog 同口径） */
    private void appendLog(FePartnerScorecard card, String stage, String action, String actor, String opinion) {
        List<PartnerScorecardLog> logs = readLogs(card.getLogs());
        logs.add(new PartnerScorecardLog()
                .setAt(today())
                .setActor(actor)
                .setAction(action)
                .setOpinion(opinion)
                .setStage(stage));
        card.setLogs(JSON.writeValueAsString(logs));
    }

    private static String today() {
        return LocalDate.now().format(DATE);
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

    private void stampCreate(FePartnerScorecard e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerScorecard e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}
