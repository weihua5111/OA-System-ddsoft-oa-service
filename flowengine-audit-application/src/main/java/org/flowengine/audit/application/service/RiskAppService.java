package org.flowengine.audit.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.RiskAssessCmd;
import org.flowengine.audit.application.dto.RiskCmd;
import org.flowengine.audit.application.dto.RiskDetail;
import org.flowengine.audit.application.dto.RiskStatusCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskAssessment;
import org.flowengine.audit.domain.model.entity.RiskCategory;
import org.flowengine.audit.domain.model.enums.RiskLevel;
import org.flowengine.audit.domain.model.enums.RiskStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RiskQuery;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.repository.RcmRepository;
import org.flowengine.audit.domain.repository.RiskCategoryRepository;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.audit.domain.rule.RiskScoringRule;
import org.flowengine.audit.domain.rule.RiskStateRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 风险库应用服务：建档、修订、评估（写评分快照 + 评估记录）、状态流转、删除保护。
 */
@Service
@RequiredArgsConstructor
public class RiskAppService {

    private static final Set<String> STRATEGIES = Set.of("AVOID", "REDUCE", "TRANSFER", "ACCEPT");

    private static final Map<String, Integer> REVIEW_MONTHS = Map.of(
            "MONTHLY", 1, "QUARTERLY", 3, "SEMI_ANNUAL", 6, "YEARLY", 12);

    private static final String DRAFT = RiskStatus.DRAFT.getCode();

    private final RiskRepository riskRepository;

    private final RiskCategoryRepository categoryRepository;

    private final RcmRepository rcmRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    private final ObjectMapper objectMapper;

    public PageData<Risk> page(RiskQuery query) {
        RiskQuery effective = query == null ? new RiskQuery() : query;
        effective.setCategoryIds(expandCategories(effective.getCategoryId()));
        return riskRepository.page(effective);
    }

    public RiskDetail detail(String id) {
        Risk risk = riskRepository.findById(id);
        if (risk == null) {
            throw new ServiceException("AUD-RISK-404 风险不存在", 404);
        }
        return new RiskDetail(risk, riskRepository.listAssessments(id, 20));
    }

    public List<HeatmapCell> heatmap() {
        return riskRepository.heatmap();
    }

    public List<RiskAssessment> recentAssessments(int limit) {
        return riskRepository.listRecentAssessments(limit);
    }

    @Transactional
    public Risk create(RiskCmd cmd, String operator) {
        String name = requireName(cmd.name());
        RiskCategory category = requireLeafCategory(cmd.categoryId());
        String strategy = requireStrategy(cmd.strategy());
        String reviewCycle = requireReviewCycle(cmd.reviewCycle());
        int isKey = requireFlag(cmd.isKey(), "关键风险标识");
        int inherentL = cmd.inherentLikelihood() == null ? 3 : cmd.inherentLikelihood();
        int inherentI = cmd.inherentImpact() == null ? 3 : cmd.inherentImpact();
        int residualL = cmd.residualLikelihood() == null ? inherentL : cmd.residualLikelihood();
        int residualI = cmd.residualImpact() == null ? inherentI : cmd.residualImpact();
        int inherentScore = RiskScoringRule.score(inherentL, inherentI);
        int residualScore = RiskScoringRule.score(residualL, residualI);

        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextRisk();
        if (riskRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-RISK-409 风险编码已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        Risk risk = new Risk();
        risk.setId(newId());
        risk.setCode(code);
        risk.setName(name);
        risk.setCategoryId(category.getId());
        risk.setCategoryName(category.getName());
        risk.setDimension(category.getDimension());
        risk.setDescription(cmd.description());
        risk.setCause(cmd.cause());
        risk.setConsequence(cmd.consequence());
        risk.setImpactObject(cmd.impactObject());
        risk.setInherentLikelihood(inherentL);
        risk.setInherentImpact(inherentI);
        risk.setInherentScore(inherentScore);
        risk.setResidualLikelihood(residualL);
        risk.setResidualImpact(residualI);
        risk.setResidualScore(residualScore);
        risk.setRiskLevel(RiskScoringRule.level(residualScore).getCode());
        risk.setStrategy(strategy);
        risk.setStatus(DRAFT);
        risk.setIsKey(isKey);
        risk.setOwnerId(cmd.ownerId());
        risk.setOwnerName(requireOwner(cmd.ownerName()));
        risk.setSourceType(hasText(cmd.sourceType()) ? cmd.sourceType() : "MANUAL");
        risk.setReviewCycle(reviewCycle);
        risk.setNextReviewAt(LocalDate.now().plusMonths(REVIEW_MONTHS.get(reviewCycle)));
        risk.setCreatedBy(operator);
        risk.setCreatedAt(now);
        risk.setUpdatedBy(operator);
        risk.setUpdatedAt(now);
        risk.setVersion(1);
        riskRepository.insert(risk);
        opLogger.log("RISK", "CREATE", risk.getId(), code, "新增风险：" + name, null, operator);
        return risk;
    }

    @Transactional
    public void update(String id, RiskCmd cmd, String operator) {
        Risk risk = load(id);
        if (RiskStateRule.isFinal(risk.getStatus())) {
            throw new ServiceException("AUD-RISK-409 已关闭或已取消的风险不可修改", 409);
        }
        Map<String, Object> before = snapshot(risk);
        risk.setName(requireName(cmd.name()));
        if (hasText(cmd.categoryId()) && !cmd.categoryId().equals(risk.getCategoryId())) {
            RiskCategory category = requireLeafCategory(cmd.categoryId());
            risk.setCategoryId(category.getId());
            risk.setCategoryName(category.getName());
            risk.setDimension(category.getDimension());
        }
        risk.setDescription(cmd.description());
        risk.setCause(cmd.cause());
        risk.setConsequence(cmd.consequence());
        risk.setImpactObject(cmd.impactObject());
        risk.setStrategy(requireStrategy(cmd.strategy()));
        risk.setIsKey(requireFlag(cmd.isKey(), "关键风险标识"));
        risk.setOwnerId(cmd.ownerId());
        risk.setOwnerName(requireOwner(cmd.ownerName()));
        risk.setReviewCycle(requireReviewCycle(cmd.reviewCycle()));
        if (hasText(cmd.sourceType())) {
            risk.setSourceType(cmd.sourceType());
        }
        risk.setUpdatedBy(operator);
        risk.setUpdatedAt(LocalDateTime.now());
        riskRepository.update(risk);
        opLogger.log("RISK", "UPDATE", id, risk.getCode(), "修改风险：" + risk.getName(),
                Map.of("before", before, "after", snapshot(risk)), operator);
    }

    @Transactional
    public RiskAssessment assess(String id, RiskAssessCmd cmd, String operator) {
        Risk risk = load(id);
        if (RiskStateRule.isFinal(risk.getStatus())) {
            throw new ServiceException("AUD-RISK-409 已关闭或已取消的风险不可评估", 409);
        }
        if (cmd == null) {
            throw new ServiceException("AUD-RISK-400 评估入参不能为空", 400);
        }
        int inherentScore = RiskScoringRule.score(cmd.likelihood(), cmd.impact());
        int residualScore = RiskScoringRule.score(cmd.residualLikelihood(), cmd.residualImpact());
        RiskLevel level = RiskScoringRule.level(residualScore);
        Map<String, Object> before = snapshot(risk);

        LocalDateTime now = LocalDateTime.now();
        risk.setInherentLikelihood(cmd.likelihood());
        risk.setInherentImpact(cmd.impact());
        risk.setInherentScore(inherentScore);
        risk.setResidualLikelihood(cmd.residualLikelihood());
        risk.setResidualImpact(cmd.residualImpact());
        risk.setResidualScore(residualScore);
        risk.setRiskLevel(level.getCode());
        risk.setLastAssessAt(now);
        risk.setNextReviewAt(LocalDate.now().plusMonths(REVIEW_MONTHS.getOrDefault(risk.getReviewCycle(), 12)));
        if (DRAFT.equals(risk.getStatus())) {
            risk.setStatus(RiskStatus.ASSESSED.getCode());
        }
        risk.setUpdatedBy(operator);
        risk.setUpdatedAt(now);
        riskRepository.update(risk);

        RiskAssessment assessment = new RiskAssessment();
        assessment.setId(newId());
        assessment.setRiskId(risk.getId());
        assessment.setRiskCode(risk.getCode());
        assessment.setRiskName(risk.getName());
        assessment.setAssessPeriod(hasText(cmd.assessPeriod()) ? cmd.assessPeriod().trim() : defaultPeriod(LocalDate.now()));
        assessment.setAssessor(operator);
        assessment.setAssessorName(operator);
        assessment.setLikelihood(cmd.likelihood());
        assessment.setImpact(cmd.impact());
        assessment.setInherentScore(inherentScore);
        assessment.setResidualLikelihood(cmd.residualLikelihood());
        assessment.setResidualImpact(cmd.residualImpact());
        assessment.setResidualScore(residualScore);
        assessment.setRiskLevel(level.getCode());
        assessment.setConclusion(cmd.conclusion());
        assessment.setSuggestion(cmd.suggestion());
        assessment.setAssessedAt(now);
        assessment.setSnapshotJson(writeJson(Map.of("before", before, "after", snapshot(risk))));
        assessment.setCreatedBy(operator);
        assessment.setCreatedAt(now);
        assessment.setUpdatedBy(operator);
        assessment.setUpdatedAt(now);
        assessment.setVersion(1);
        riskRepository.insertAssessment(assessment);
        opLogger.log("RISK", "ASSESS", id, risk.getCode(),
                "风险评估：" + risk.getName() + "（剩余分值 " + residualScore + " / " + level.getLabel() + "）",
                Map.of("before", before, "after", snapshot(risk)), operator);
        return assessment;
    }

    @Transactional
    public void changeStatus(String id, RiskStatusCmd cmd, String operator) {
        Risk risk = load(id);
        if (cmd == null || !hasText(cmd.status())) {
            throw new ServiceException("AUD-RISK-400 目标状态不能为空", 400);
        }
        String target = cmd.status().trim();
        RiskStateRule.assertTransit(risk.getStatus(), target);
        if (RiskStatus.ACTIVE.getCode().equals(target) && risk.getLastAssessAt() == null) {
            throw new ServiceException("AUD-RISK-409 未完成评估的风险不能进入监控状态", 409);
        }
        String from = risk.getStatus();
        risk.setStatus(target);
        risk.setUpdatedBy(operator);
        risk.setUpdatedAt(LocalDateTime.now());
        riskRepository.update(risk);
        opLogger.log("RISK", "STATUS", id, risk.getCode(),
                "风险状态 " + from + " -> " + target + (hasText(cmd.reason()) ? "；原因：" + cmd.reason().trim() : ""),
                Map.of("from", from, "to", target), operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        Risk risk = load(id);
        String status = risk.getStatus();
        if (!DRAFT.equals(status) && !RiskStatus.ASSESSED.getCode().equals(status) && !RiskStatus.CANCELLED.getCode().equals(status)) {
            throw new ServiceException("AUD-RISK-409 仅草稿、已评估或已取消的风险可删除", 409);
        }
        if (rcmRepository.countItemsByRisk(id) > 0) {
            throw new ServiceException("AUD-RISK-409 风险已被 RCM 控制矩阵引用，不可删除", 409);
        }
        riskRepository.softDelete(id);
        opLogger.log("RISK", "DELETE", id, risk.getCode(), "删除风险：" + risk.getName(), snapshot(risk), operator);
    }

    private Risk load(String id) {
        Risk risk = riskRepository.findById(id);
        if (risk == null) {
            throw new ServiceException("AUD-RISK-404 风险不存在", 404);
        }
        return risk;
    }

    private RiskCategory requireLeafCategory(String categoryId) {
        if (!hasText(categoryId)) {
            throw new ServiceException("AUD-RISK-400 风险分类不能为空", 400);
        }
        RiskCategory category = categoryRepository.findById(categoryId);
        if (category == null) {
            throw new ServiceException("AUD-RISK-404 风险分类不存在", 404);
        }
        if (!categoryRepository.listDescendants(category.getPath() + "/").isEmpty()) {
            throw new ServiceException("AUD-RISK-422 风险必须挂在最末级分类下", 422);
        }
        return category;
    }

    private List<String> expandCategories(String categoryId) {
        if (!hasText(categoryId)) {
            return null;
        }
        RiskCategory root = categoryRepository.findById(categoryId);
        if (root == null) {
            return List.of(categoryId);
        }
        List<String> ids = new ArrayList<>();
        ids.add(root.getId());
        for (RiskCategory child : categoryRepository.listDescendants(root.getPath() + "/")) {
            ids.add(child.getId());
        }
        return ids;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-RISK-400 风险名称不能为空", 400);
        }
        return name.trim();
    }

    private static String requireOwner(String ownerName) {
        if (!hasText(ownerName)) {
            throw new ServiceException("AUD-RISK-400 风险责任人不能为空", 400);
        }
        return ownerName.trim();
    }

    private static String requireStrategy(String strategy) {
        if (!STRATEGIES.contains(strategy)) {
            throw new ServiceException("AUD-RISK-400 风险应对策略仅支持 AVOID/REDUCE/TRANSFER/ACCEPT", 400);
        }
        return strategy;
    }

    private static String requireReviewCycle(String reviewCycle) {
        if (!REVIEW_MONTHS.containsKey(reviewCycle)) {
            throw new ServiceException("AUD-RISK-400 评估周期仅支持 MONTHLY/QUARTERLY/SEMI_ANNUAL/YEARLY", 400);
        }
        return reviewCycle;
    }

    private static int requireFlag(Integer value, String field) {
        if (value == null) {
            return 0;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException("AUD-RISK-400 " + field + "只能为 0 或 1", 400);
        }
        return value;
    }

    private String defaultPeriod(LocalDate date) {
        return date.getYear() + (date.getMonthValue() <= 6 ? "H1" : "H2");
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new ServiceException("AUD-RISK-500 评估快照序列化失败", 500);
        }
    }

    private static Map<String, Object> snapshot(Risk risk) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("status", risk.getStatus());
        map.put("inherentLikelihood", risk.getInherentLikelihood());
        map.put("inherentImpact", risk.getInherentImpact());
        map.put("inherentScore", risk.getInherentScore());
        map.put("residualLikelihood", risk.getResidualLikelihood());
        map.put("residualImpact", risk.getResidualImpact());
        map.put("residualScore", risk.getResidualScore());
        map.put("riskLevel", risk.getRiskLevel());
        return map;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}