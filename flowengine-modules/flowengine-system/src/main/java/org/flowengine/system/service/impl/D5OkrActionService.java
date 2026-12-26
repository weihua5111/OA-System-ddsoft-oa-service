package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.FeOkrKeyResult;
import org.flowengine.system.domain.FeOkrObjective;
import org.flowengine.system.domain.FeOkrRelation;
import org.flowengine.system.domain.FeOkrReview;
import org.flowengine.system.domain.FeOkrScore;
import org.flowengine.system.mapper.FeOkrKeyResultMapper;
import org.flowengine.system.mapper.FeOkrObjectiveMapper;
import org.flowengine.system.mapper.FeOkrRelationMapper;
import org.flowengine.system.mapper.FeOkrReviewMapper;
import org.flowengine.system.mapper.FeOkrScoreMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * OKR 域 D5 Action 语义：
 * 目标草稿与评分建议不落分，对齐关系做有向图无环校验，评分定稿写真实评分行与 Outbox。
 */
@Service
@RequiredArgsConstructor
public class D5OkrActionService {

    private static final String ACTION_ALIGN = "d50301.okr.align";
    private static final String ACTION_FINALIZE = "d50302.okr.score.finalize";
    private static final Set<String> RELATION_TYPES = Set.of("ALIGN", "SUPPORT", "DEPENDS", "对齐");
    private static final List<String> KR_DRAFTS = List.of("明确可量化交付指标", "拆解关键里程碑节点", "建立周度复盘与风险预警");

    private final D5ActionSupport support;
    private final FeOkrObjectiveMapper objectiveMapper;
    private final FeOkrKeyResultMapper krMapper;
    private final FeOkrRelationMapper relationMapper;
    private final FeOkrReviewMapper reviewMapper;
    private final FeOkrScoreMapper scoreMapper;

    public Map<String, Object> queryOkrs(Long cycleId, String status, String keyword) {
        String tenantId = support.requirePermission("okr:goal:query");
        List<FeOkrObjective> objectives = objectiveMapper.selectList(new LambdaQueryWrapper<FeOkrObjective>()
                .eq(FeOkrObjective::getTenantId, tenantId)
                .eq(FeOkrObjective::getDelFlag, "0")
                .eq(cycleId != null, FeOkrObjective::getCycleId, cycleId)
                .eq(status != null && !status.isBlank(), FeOkrObjective::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w.like(FeOkrObjective::getTitle, keyword)
                        .or().like(FeOkrObjective::getObjectiveNo, keyword))
                .orderByAsc(FeOkrObjective::getLevel).orderByAsc(FeOkrObjective::getSortOrder));
        List<FeOkrKeyResult> krs = krMapper.selectList(new LambdaQueryWrapper<FeOkrKeyResult>()
                .eq(FeOkrKeyResult::getTenantId, tenantId).eq(FeOkrKeyResult::getDelFlag, "0"));
        List<FeOkrRelation> relations = objectiveRelations(tenantId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (FeOkrObjective objective : objectives) {
            Map<String, Object> row = D5ActionSupport.map();
            row.put("objective", objective);
            row.put("keyResults", krs.stream().filter(kr -> objective.getId().equals(kr.getObjectiveId())).toList());
            row.put("alignments", relations.stream()
                    .filter(r -> objective.getId().equals(r.getSourceId())).toList());
            rows.add(row);
        }
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("cycleId", cycleId);
        return out;
    }

    public Map<String, Object> draftOkr(Long cycleId, String title, Long ownerId, String requestKey) {
        String tenantId = support.requirePermission("okr:goal:add");
        Long cycle = support.requireId(cycleId, "cycleId", "D5_OKR_CYCLE_REQUIRED");
        String goal = support.requireText(title, "title", "D5_OKR_TITLE_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        Long owner = ownerId == null ? support.actorId() : ownerId;
        Map<String, Object> objective = D5ActionSupport.map();
        objective.put("cycleId", cycle);
        objective.put("title", goal);
        objective.put("ownerId", owner);
        objective.put("parentId", 0L);
        objective.put("level", 1);
        objective.put("weight", BigDecimal.ONE);
        objective.put("progress", 0);
        objective.put("status", "draft");
        objective.put("tenantId", tenantId);
        List<Map<String, Object>> drafts = new ArrayList<>();
        double[] weights = {0.4, 0.35, 0.25};
        for (int i = 0; i < KR_DRAFTS.size(); i++) {
            Map<String, Object> kr = D5ActionSupport.map();
            kr.put("title", goal + " · " + KR_DRAFTS.get(i));
            kr.put("ownerId", owner);
            kr.put("weight", BigDecimal.valueOf(weights[i]));
            kr.put("status", "draft");
            drafts.add(kr);
        }
        Map<String, Object> out = D5ActionSupport.result(drafts);
        out.put("id", "D5-OKR-" + draftKey(tenantId, key));
        out.put("status", "DRAFT");
        out.put("requestKey", key);
        out.put("objective", objective);
        out.put("idempotent", support.alreadyExecuted("d50301.okr.draft", tenantId, key));
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> alignOkr(Long objectiveId, Long targetObjectiveId,
                                        String relationType, String requestKey) {
        String tenantId = support.requirePermission("okr:relation:add");
        Long source = support.requireId(objectiveId, "objectiveId", "D5_OKR_SOURCE_REQUIRED");
        Long target = support.requireId(targetObjectiveId, "targetObjectiveId", "D5_OKR_TARGET_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        String type = relationType == null || relationType.isBlank() ? "ALIGN" : relationType.trim().toUpperCase();
        if (!RELATION_TYPES.contains(type)) {
            throw new ServiceException("[D5_OKR_RELATION_TYPE_INVALID] 对齐关系类型非法: " + relationType);
        }
        if (source.equals(target)) {
            throw new ServiceException("[D5_OKR_ALIGN_SELF] 目标不能与自身建立对齐关系");
        }
        requireObjective(tenantId, source);
        requireObjective(tenantId, target);
        if (support.alreadyExecuted(ACTION_ALIGN, tenantId, key)) {
            return alignResult(null, source, target, type, key, true);
        }
        List<FeOkrRelation> relations = objectiveRelations(tenantId);
        boolean exists = relations.stream().anyMatch(r -> source.equals(r.getSourceId()) && target.equals(r.getTargetId()));
        if (exists) {
            return alignResult(null, source, target, type, key, true);
        }
        if (hasPath(relations, target, source)) {
            throw new ServiceException("[D5_OKR_ALIGN_CYCLE] 对齐关系形成环，已拒绝");
        }
        FeOkrRelation row = new FeOkrRelation();
        row.setSourceType("objective");
        row.setSourceId(source);
        row.setTargetType("objective");
        row.setTargetId(target);
        row.setDelFlag("0");
        row.setTenantId(tenantId);
        row.setVersion(0);
        row.setCreateBy(support.actorId());
        row.setCreateTime(LocalDateTime.now());
        relationMapper.insert(row);
        support.appendEvent("D5OkrAligned", "D5OkrRelation", String.valueOf(row.getId()), tenantId, key,
                Map.of("sourceObjectiveId", source, "targetObjectiveId", target, "relationType", type));
        return alignResult(row, source, target, type, key, false);
    }

    private Map<String, Object> alignResult(FeOkrRelation row, Long source, Long target,
                                            String type, String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", row == null ? null : row.getId());
        out.put("sourceObjectiveId", source);
        out.put("targetObjectiveId", target);
        out.put("relationType", type);
        out.put("status", "ALIGNED");
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    private List<FeOkrRelation> objectiveRelations(String tenantId) {
        return relationMapper.selectList(new LambdaQueryWrapper<FeOkrRelation>()
                .eq(FeOkrRelation::getTenantId, tenantId)
                .eq(FeOkrRelation::getDelFlag, "0")
                .eq(FeOkrRelation::getSourceType, "objective")
                .eq(FeOkrRelation::getTargetType, "objective"));
    }

    private boolean hasPath(List<FeOkrRelation> relations, Long from, Long to) {
        Map<Long, List<Long>> graph = new LinkedHashMap<>();
        for (FeOkrRelation r : relations) {
            graph.computeIfAbsent(r.getSourceId(), k -> new ArrayList<>()).add(r.getTargetId());
        }
        Deque<Long> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(from);
        visited.add(from);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            if (to.equals(current)) {
                return true;
            }
            for (Long next : graph.getOrDefault(current, List.of())) {
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return false;
    }

    public Map<String, Object> queryOkrReviews(Long objectiveId, String reviewType) {
        String tenantId = support.requirePermission("okr:review:list");
        List<FeOkrReview> rows = reviewMapper.selectList(new LambdaQueryWrapper<FeOkrReview>()
                .eq(FeOkrReview::getTenantId, tenantId)
                .eq(FeOkrReview::getDelFlag, "0")
                .eq(objectiveId != null, FeOkrReview::getObjectiveId, objectiveId)
                .and(reviewType != null && !reviewType.isBlank(), w -> w.eq(FeOkrReview::getStatus, reviewType)
                        .or().like(FeOkrReview::getTitle, reviewType))
                .orderByDesc(FeOkrReview::getCreateTime));
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("objectiveId", objectiveId);
        out.put("reviewType", reviewType);
        return out;
    }

    public Map<String, Object> suggestOkrScore(Long objectiveId) {
        String tenantId = support.requirePermission("okr:score:list");
        Long id = support.requireId(objectiveId, "objectiveId", "D5_OBJECTIVE_ID_REQUIRED");
        FeOkrObjective objective = requireObjective(tenantId, id);
        List<FeOkrKeyResult> krs = krMapper.selectList(new LambdaQueryWrapper<FeOkrKeyResult>()
                .eq(FeOkrKeyResult::getTenantId, tenantId).eq(FeOkrKeyResult::getDelFlag, "0")
                .eq(FeOkrKeyResult::getObjectiveId, id));
        List<Map<String, Object>> suggestions = new ArrayList<>();
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (FeOkrKeyResult kr : krs) {
            BigDecimal ratio = krRatio(kr);
            BigDecimal weight = kr.getWeight() == null ? BigDecimal.ONE : kr.getWeight();
            weightedSum = weightedSum.add(ratio.multiply(weight));
            weightSum = weightSum.add(weight);
            Map<String, Object> row = D5ActionSupport.map();
            row.put("keyResultId", kr.getId());
            row.put("title", kr.getTitle());
            row.put("suggestScore", ratio);
            suggestions.add(row);
        }
        BigDecimal suggested = weightSum.compareTo(BigDecimal.ZERO) <= 0
                ? nvl(objective.getProgress()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)
                : weightedSum.divide(weightSum, 4, RoundingMode.HALF_UP);
        Map<String, Object> out = D5ActionSupport.result(suggestions);
        out.put("objectiveId", id);
        out.put("suggestedScore", suggested);
        out.put("scoreLevel", level(suggested));
        out.put("note", "仅生成评分建议，不落分");
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> finalizeOkrScore(Long objectiveId, BigDecimal score, String comment, String requestKey) {
        String tenantId = support.requirePermission("okr:score:score");
        Long id = support.requireId(objectiveId, "objectiveId", "D5_OBJECTIVE_ID_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        if (score == null) {
            throw new ServiceException("[D5_OKR_SCORE_REQUIRED] 缺少必填参数: score");
        }
        BigDecimal normalized = score.compareTo(BigDecimal.ONE) > 0 ? score.movePointLeft(2) : score;
        if (normalized.compareTo(BigDecimal.ZERO) < 0 || normalized.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("[D5_OKR_SCORE_INVALID] 评分必须介于 0 与 1 之间");
        }
        FeOkrObjective objective = requireObjective(tenantId, id);
        if (support.alreadyExecuted(ACTION_FINALIZE, tenantId, key)) {
            return scoreResult(null, id, normalized, comment, key, true);
        }
        FeOkrScore row = scoreMapper.selectOne(new LambdaQueryWrapper<FeOkrScore>()
                .eq(FeOkrScore::getTenantId, tenantId).eq(FeOkrScore::getDelFlag, "0")
                .eq(FeOkrScore::getObjectiveId, id).eq(FeOkrScore::getTargetType, "objective")
                .last("LIMIT 1"));
        if (row != null && "1".equals(row.getLockedFlag())) {
            throw new ServiceException("[D5_OKR_SCORE_LOCKED] 评分已定稿锁定，不能重复定稿");
        }
        LocalDateTime now = LocalDateTime.now();
        row = prepareScoreRow(tenantId, objective, row, normalized, comment, now);
        if (row.getId() == null) {
            scoreMapper.insert(row);
        } else {
            scoreMapper.updateById(row);
        }
        support.appendEvent("D5OkrScoreFinalized", "D5OkrScore", String.valueOf(row.getId()), tenantId, key,
                Map.of("objectiveId", id, "finalScore", normalized, "scoreLevel", row.getScoreLevel()));
        return scoreResult(row, id, normalized, comment, key, false);
    }

    private FeOkrScore prepareScoreRow(String tenantId, FeOkrObjective objective, FeOkrScore row,
                                       BigDecimal normalized, String comment, LocalDateTime now) {
        if (row == null) {
            row = new FeOkrScore();
            row.setTenantId(tenantId);
            row.setCycleId(objective.getCycleId());
            row.setObjectiveId(objective.getId());
            row.setOwnerId(objective.getOwnerId());
            row.setDeptId(objective.getDeptId());
            row.setTargetType("objective");
            row.setVersion(0);
            row.setCreateBy(support.actorId());
            row.setCreateTime(now);
        }
        row.setFinalScore(normalized);
        row.setScoreLevel(level(normalized));
        row.setAdjustReason(comment);
        row.setLockedFlag("1");
        row.setLockTime(now);
        row.setScorerId(support.actorId());
        row.setScoreTime(now);
        row.setUpdateBy(support.actorId());
        row.setUpdateTime(now);
        row.setVersion(row.getVersion() == null ? 1 : row.getVersion() + 1);
        return row;
    }

    private Map<String, Object> scoreResult(FeOkrScore row, Long objectiveId, BigDecimal score,
                                            String comment, String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", row == null ? null : row.getId());
        out.put("objectiveId", objectiveId);
        out.put("score", score);
        out.put("scoreLevel", level(score));
        out.put("comment", comment);
        out.put("status", "FINALIZED");
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    private FeOkrObjective requireObjective(String tenantId, Long id) {
        FeOkrObjective row = objectiveMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_OKR_OBJECTIVE_NOT_FOUND] OKR 目标不存在或跨租户: " + id);
        }
        return row;
    }

    private static BigDecimal krRatio(FeOkrKeyResult kr) {
        if (kr.getProgress() != null) {
            return BigDecimal.valueOf(kr.getProgress()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        }
        if (kr.getStartValue() != null && kr.getTargetValue() != null && kr.getCurrentValue() != null) {
            BigDecimal span = kr.getTargetValue().subtract(kr.getStartValue());
            if (span.compareTo(BigDecimal.ZERO) != 0) {
                return kr.getCurrentValue().subtract(kr.getStartValue()).divide(span, 4, RoundingMode.HALF_UP);
            }
        }
        return BigDecimal.ZERO;
    }

    private static String level(BigDecimal score) {
        if (score.compareTo(new BigDecimal("0.9")) >= 0) {
            return "excellent";
        }
        if (score.compareTo(new BigDecimal("0.7")) >= 0) {
            return "good";
        }
        if (score.compareTo(new BigDecimal("0.5")) >= 0) {
            return "normal";
        }
        return "low";
    }

    private static BigDecimal nvl(Integer value) {
        return value == null ? BigDecimal.ZERO : BigDecimal.valueOf(value);
    }

    private static String draftKey(String tenantId, String requestKey) {
        return UUID.nameUUIDFromBytes((tenantId + ":" + requestKey).getBytes(StandardCharsets.UTF_8))
                .toString().substring(0, 12).toUpperCase();
    }
}
