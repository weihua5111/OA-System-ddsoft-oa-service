package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.PmActivity;
import org.flowengine.system.domain.PmBudgetItem;
import org.flowengine.system.domain.PmCostRecord;
import org.flowengine.system.domain.PmDailySnapshot;
import org.flowengine.system.domain.PmIssue;
import org.flowengine.system.domain.PmProject;
import org.flowengine.system.domain.PmRisk;
import org.flowengine.system.mapper.PmActivityMapper;
import org.flowengine.system.mapper.PmBudgetItemMapper;
import org.flowengine.system.mapper.PmCostRecordMapper;
import org.flowengine.system.mapper.PmDailySnapshotMapper;
import org.flowengine.system.mapper.PmIssueMapper;
import org.flowengine.system.mapper.PmProjectMapper;
import org.flowengine.system.mapper.PmRiskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * PM 风险与预算域 D5 Action 语义：
 * 风险查询带预算成本口径，预算分析基于真实预算行、费用记录与快照做确定性 EVM 计算。
 */
@Service
@RequiredArgsConstructor
public class D5PmRiskActionService {

    private static final String ACTION_MITIGATE = "d50102.risk.mitigate";
    private static final Set<String> RISK_STATUSES = Set.of("open", "occurred", "closed");
    private static final Set<String> RISK_STRATEGIES = Set.of("avoid", "mitigate", "transfer", "accept");

    private final D5ActionSupport support;
    private final PmRiskMapper riskMapper;
    private final PmIssueMapper issueMapper;
    private final PmBudgetItemMapper budgetMapper;
    private final PmCostRecordMapper costMapper;
    private final PmDailySnapshotMapper snapshotMapper;
    private final PmProjectMapper projectMapper;
    private final PmActivityMapper activityMapper;

    public Map<String, Object> queryRisks(Long projectId, String level, String status) {
        String tenantId = support.requirePermission("pm:risk:query");
        List<PmRisk> risks = riskMapper.selectList(new LambdaQueryWrapper<PmRisk>()
                .eq(PmRisk::getTenantId, tenantId).eq(PmRisk::getDelFlag, "0")
                .eq(projectId != null, PmRisk::getProjectId, projectId)
                .eq(level != null && !level.isBlank(), PmRisk::getLevel, level)
                .eq(status != null && !status.isBlank(), PmRisk::getStatus, status)
                .orderByDesc(PmRisk::getScore));
        List<PmIssue> issues = issueMapper.selectList(new LambdaQueryWrapper<PmIssue>()
                .eq(PmIssue::getTenantId, tenantId).eq(PmIssue::getDelFlag, "0")
                .eq(projectId != null, PmIssue::getProjectId, projectId)
                .orderByDesc(PmIssue::getId));
        Map<String, Object> out = D5ActionSupport.result(risks);
        out.put("issues", issues);
        out.put("budgetCaliber", budgetCaliber(tenantId, projectId));
        return out;
    }

    private Map<String, Object> budgetCaliber(String tenantId, Long projectId) {
        List<PmBudgetItem> budgets = budgetMapper.selectList(new LambdaQueryWrapper<PmBudgetItem>()
                .eq(PmBudgetItem::getTenantId, tenantId).eq(PmBudgetItem::getDelFlag, "0")
                .eq(projectId != null, PmBudgetItem::getProjectId, projectId));
        List<PmCostRecord> costs = costMapper.selectList(new LambdaQueryWrapper<PmCostRecord>()
                .eq(PmCostRecord::getTenantId, tenantId).eq(PmCostRecord::getDelFlag, "0")
                .eq(projectId != null, PmCostRecord::getProjectId, projectId));
        Map<String, Object> out = D5ActionSupport.map();
        out.put("plannedAmount", sum(budgets, true));
        out.put("committedAmount", sum(budgets, false));
        out.put("actualAmount", costs.stream().map(PmCostRecord::getAmount)
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add));
        return out;
    }

    private BigDecimal sum(List<PmBudgetItem> rows, boolean planned) {
        return rows.stream().map(row -> planned ? row.getPlannedAmount() : row.getCommittedAmount())
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Map<String, Object> analyzeBudget(Long projectId) {
        String tenantId = support.requirePermission("pm:budget:query");
        Long id = support.requireId(projectId, "projectId", "D5_PROJECT_ID_REQUIRED");
        PmProject project = projectMapper.selectById(id);
        if (project == null || !tenantId.equals(project.getTenantId())) {
            throw new ServiceException("[D5_PROJECT_NOT_FOUND] 项目不存在或跨租户: " + id);
        }
        Map<String, BigDecimal> actualBySubject = new LinkedHashMap<>();
        for (PmCostRecord cost : costMapper.selectList(new LambdaQueryWrapper<PmCostRecord>()
                .eq(PmCostRecord::getTenantId, tenantId).eq(PmCostRecord::getDelFlag, "0")
                .eq(PmCostRecord::getProjectId, id))) {
            if (cost.getAmount() != null) {
                actualBySubject.merge(nullToEmpty(cost.getSubject()), cost.getAmount(), BigDecimal::add);
            }
        }
        List<PmBudgetItem> items = budgetMapper.selectList(new LambdaQueryWrapper<PmBudgetItem>()
                .eq(PmBudgetItem::getTenantId, tenantId).eq(PmBudgetItem::getDelFlag, "0")
                .eq(PmBudgetItem::getProjectId, id));
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal plannedTotal = BigDecimal.ZERO;
        BigDecimal committedTotal = BigDecimal.ZERO;
        BigDecimal actualTotal = BigDecimal.ZERO;
        for (PmBudgetItem item : items) {
            BigDecimal planned = nvl(item.getPlannedAmount());
            BigDecimal committed = nvl(item.getCommittedAmount());
            BigDecimal actual = nvl(actualBySubject.get(nullToEmpty(item.getSubject())));
            plannedTotal = plannedTotal.add(planned);
            committedTotal = committedTotal.add(committed);
            actualTotal = actualTotal.add(actual);
            Map<String, Object> row = D5ActionSupport.map();
            row.put("id", item.getId());
            row.put("subject", item.getSubject());
            row.put("name", item.getName());
            row.put("plannedAmount", planned);
            row.put("committedAmount", committed);
            row.put("actualAmount", actual);
            rows.add(row);
        }
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("projectId", id);
        out.put("plannedTotal", plannedTotal);
        out.put("committedTotal", committedTotal);
        out.put("actualTotal", actualTotal);
        out.put("evm", evm(tenantId, id, plannedTotal));
        return out;
    }

    private Map<String, Object> evm(String tenantId, Long projectId, BigDecimal bac) {
        List<PmDailySnapshot> snapshots = snapshotMapper.selectList(new LambdaQueryWrapper<PmDailySnapshot>()
                .eq(PmDailySnapshot::getTenantId, tenantId)
                .eq(PmDailySnapshot::getProjectId, projectId)
                .orderByDesc(PmDailySnapshot::getSnapshotDate));
        PmDailySnapshot latest = snapshots.stream()
                .filter(s -> s.getEv() != null && s.getAc() != null)
                .findFirst().orElse(null);
        Map<String, Object> out = D5ActionSupport.map();
        out.put("bac", bac);
        if (latest == null) {
            out.put("available", false);
            return out;
        }
        BigDecimal pv = nvl(latest.getPv());
        BigDecimal ev = latest.getEv();
        BigDecimal ac = latest.getAc();
        out.put("available", true);
        out.put("snapshotDate", latest.getSnapshotDate());
        out.put("pv", pv);
        out.put("ev", ev);
        out.put("ac", ac);
        out.put("cv", ev.subtract(ac));
        out.put("sv", ev.subtract(pv));
        out.put("cpi", ratio(ev, ac));
        out.put("spi", ratio(ev, pv));
        BigDecimal cpi = ratio(ev, ac);
        out.put("eac", cpi.compareTo(BigDecimal.ZERO) <= 0 ? null : bac.divide(cpi, 2, RoundingMode.HALF_UP));
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> mitigateRisk(Long riskId, String strategy, String status, String requestKey) {
        String tenantId = support.requirePermission("pm:risk:edit");
        Long id = support.requireId(riskId, "riskId", "D5_RISK_ID_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        if (strategy != null && !strategy.isBlank() && !RISK_STRATEGIES.contains(strategy)) {
            throw new ServiceException("[D5_RISK_STRATEGY_INVALID] 风险应对策略非法: " + strategy);
        }
        String nextStatus = status == null || status.isBlank() ? "closed" : status;
        if (!RISK_STATUSES.contains(nextStatus)) {
            throw new ServiceException("[D5_RISK_STATUS_INVALID] 风险状态非法: " + nextStatus);
        }
        PmRisk row = riskMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_RISK_NOT_FOUND] 风险不存在或跨租户: " + id);
        }
        if (support.alreadyExecuted(ACTION_MITIGATE, tenantId, key)) {
            return mitigateResult(row, key, true);
        }
        if ("closed".equals(row.getStatus())) {
            throw new ServiceException("[D5_RISK_ALREADY_CLOSED] 已关闭风险不能重复应对");
        }
        String from = row.getStatus();
        String nextStrategy = strategy == null || strategy.isBlank()
                ? (row.getStrategy() == null ? "mitigate" : row.getStrategy()) : strategy;
        row.setStrategy(nextStrategy);
        row.setStatus(nextStatus);
        row.setVersion(row.getVersion() == null ? 1 : row.getVersion() + 1);
        row.setUpdateBy(String.valueOf(support.actorId()));
        row.setUpdateTime(LocalDateTime.now());
        riskMapper.updateById(row);
        PmActivity activity = new PmActivity();
        activity.setTenantId(tenantId);
        activity.setProjectId(row.getProjectId());
        activity.setTargetType("pm_risk");
        activity.setTargetId(id);
        activity.setAction(ACTION_MITIGATE);
        activity.setFieldDiffs("{\"status\":\"" + from + "\"->\"" + nextStatus
                + "\",\"strategy\":\"" + nextStrategy + "\"}");
        activity.setOperatorId(support.actorId());
        activity.setCreateBy(String.valueOf(support.actorId()));
        activity.setCreateTime(LocalDateTime.now());
        activityMapper.insert(activity);
        support.appendEvent("D5RiskMitigated", "D5PmRisk", String.valueOf(id), tenantId, key,
                Map.of("fromStatus", from, "status", nextStatus, "strategy", nextStrategy));
        return mitigateResult(row, key, false);
    }

    private Map<String, Object> mitigateResult(PmRisk row, String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", row.getId());
        out.put("projectId", row.getProjectId());
        out.put("status", row.getStatus());
        out.put("strategy", row.getStrategy());
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return numerator.divide(denominator, 4, RoundingMode.HALF_UP);
    }
}
