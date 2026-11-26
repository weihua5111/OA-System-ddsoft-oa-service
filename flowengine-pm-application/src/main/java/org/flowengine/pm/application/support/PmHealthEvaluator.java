package org.flowengine.pm.application.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmBaselineItemRepository;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.flowengine.pm.domain.repository.PmBudgetItemRepository;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.service.EvmCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 项目健康度评估（20261127-chenweihua，B10）
 * <p>
 * RAG 四维（进度/成本/风险/问题）取最差；每维返回触发指标与理由，可解释不黑箱。
 * 人工覆写（health_manual='1'）优先于计算值，但维度明细仍按实时数据给出供对照。
 */
@Component
@RequiredArgsConstructor
public class PmHealthEvaluator {

    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmBudgetItemRepository budgetItemRepository;
    private final PmCostRecordRepository costRecordRepository;
    private final PmBaselineRepository baselineRepository;
    private final PmBaselineItemRepository baselineItemRepository;

    private static final BigDecimal SPI_GREEN = new BigDecimal("0.95");
    private static final BigDecimal SPI_YELLOW = new BigDecimal("0.9");
    private static final BigDecimal CPI_GREEN = new BigDecimal("0.95");
    private static final BigDecimal CPI_YELLOW = new BigDecimal("0.8");

    /** 便捷入口（20261127-chenweihua：B11 报表侧调用）：自取数 + 算 EVM 后走五参评估 */
    public Map<String, Object> evaluate(PmProject project) {
        List<PmTask> tasks = taskRepository.selectByProjectId(project.getId());
        List<PmRisk> risks = riskRepository.selectByProjectId(project.getId());
        List<PmIssue> issues = issueRepository.selectByProjectId(project.getId());
        return evaluate(project, tasks, risks, issues, computeEvm(project, tasks));
    }

    private EvmCalculator.Evm computeEvm(PmProject project, List<PmTask> tasks) {
        BigDecimal bac = BigDecimal.ZERO;
        for (PmBudgetItem b : budgetItemRepository.selectByProjectId(project.getId())) {
            bac = bac.add(b.getPlannedAmount() == null ? BigDecimal.ZERO : b.getPlannedAmount());
        }
        if (bac.compareTo(BigDecimal.ZERO) == 0 && project.getBudgetTotal() != null) {
            bac = project.getBudgetTotal();
        }
        if (bac.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal ac = BigDecimal.ZERO;
        for (PmCostRecord c : costRecordRepository.selectByProjectId(project.getId())) {
            ac = ac.add(c.getAmount() == null ? BigDecimal.ZERO : c.getAmount());
        }
        BigDecimal totalEst = BigDecimal.ZERO;
        for (PmTask t : tasks) {
            totalEst = totalEst.add(t.getEstimatedHours() == null ? BigDecimal.ZERO : t.getEstimatedHours());
        }
        LambdaQueryWrapper<PmBaseline> bw = new LambdaQueryWrapper<>();
        bw.eq(PmBaseline::getProjectId, project.getId()).orderByDesc(PmBaseline::getVersionNo).last("LIMIT 1");
        List<PmBaseline> baselines = baselineRepository.selectList(bw);
        Map<Long, PmBaselineItem> blByTask = new LinkedHashMap<>();
        if (!baselines.isEmpty()) {
            for (PmBaselineItem it : baselineItemRepository.selectList(new LambdaQueryWrapper<PmBaselineItem>()
                    .eq(PmBaselineItem::getBaselineId, baselines.get(0).getId()))) {
                if ("task".equals(it.getObjectType())) {
                    blByTask.put(it.getObjectId(), it);
                }
            }
        }
        List<EvmCalculator.EvmTask> evmTasks = new ArrayList<>();
        for (PmTask t : tasks) {
            BigDecimal est = t.getEstimatedHours() == null ? BigDecimal.ZERO : t.getEstimatedHours();
            BigDecimal weight = totalEst.compareTo(BigDecimal.ZERO) > 0
                    ? bac.multiply(est).divide(totalEst, 4, RoundingMode.HALF_UP)
                    : bac.divide(BigDecimal.valueOf(Math.max(tasks.size(), 1)), 4, RoundingMode.HALF_UP);
            PmBaselineItem bl = blByTask.get(t.getId());
            LocalDate bs = bl != null ? bl.getPlannedStart() : t.getBaselineStart();
            LocalDate be = bl != null ? bl.getPlannedEnd() : t.getBaselineEnd();
            evmTasks.add(new EvmCalculator.EvmTask(weight, t.getProgress() == null ? 0 : t.getProgress(), bs, be));
        }
        return new EvmCalculator().compute(bac, evmTasks, ac, LocalDate.now(), false);
    }

    /**
     * @param evm 挣值结果（未设预算项目传 null，成本维不参与评估）
     * @return {health, dimensions:[{dim,level,reason,metrics}]}
     */
    public Map<String, Object> evaluate(PmProject project, List<PmTask> tasks, List<PmRisk> risks,
                                        List<PmIssue> issues, EvmCalculator.Evm evm) {
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> dimensions = new ArrayList<>();
        dimensions.add(scheduleDimension(project, tasks, evm, today));
        dimensions.add(costDimension(evm));
        dimensions.add(riskDimension(risks));
        dimensions.add(issueDimension(issues, today));
        String health = "green";
        for (Map<String, Object> dim : dimensions) {
            health = worse(health, (String) dim.get("level"));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        // 人工覆写优先：PM 判断可压过指标（留 reason 供追溯）；'0'=未覆写
        if ("1".equals(project.getHealthManual())) {
            result.put("health", project.getHealthManual());
            result.put("healthManual", project.getHealthManual());
            result.put("healthReason", project.getHealthReason());
            result.put("computedHealth", health);
        } else {
            result.put("health", health);
        }
        result.put("dimensions", dimensions);
        return result;
    }

    /** 进度维：SPI 优先，无 SPI 用 progress/时间消耗比；里程碑滑期独立判定后取最差 */
    private Map<String, Object> scheduleDimension(PmProject project, List<PmTask> tasks,
                                                  EvmCalculator.Evm evm, LocalDate today) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        List<String> reasons = new ArrayList<>();
        String level = "green";
        BigDecimal spi = evm == null ? null : evm.spi();
        int progress = project.getProgress() == null ? 0 : project.getProgress();
        metrics.put("progress", progress);
        if (spi != null) {
            metrics.put("spi", spi);
            if (spi.compareTo(SPI_YELLOW) < 0) {
                level = "red";
                reasons.add("SPI " + spi.toPlainString() + " < 0.9，进度严重落后");
            } else if (spi.compareTo(SPI_GREEN) < 0) {
                level = "yellow";
                reasons.add("SPI " + spi.toPlainString() + " 处于 0.9–0.95，进度偏慢");
            } else {
                reasons.add("SPI " + spi.toPlainString() + " ≥ 0.95");
            }
        } else if (project.getPlannedStart() != null && project.getPlannedEnd() != null
                && project.getPlannedEnd().isAfter(project.getPlannedStart())
                && !today.isBefore(project.getPlannedStart())) {
            long total = ChronoUnit.DAYS.between(project.getPlannedStart(), project.getPlannedEnd()) + 1;
            long elapsed = Math.min(ChronoUnit.DAYS.between(project.getPlannedStart(), today) + 1, total);
            BigDecimal elapsedRatio = BigDecimal.valueOf(elapsed).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
            metrics.put("elapsedRatio", elapsedRatio);
            if (elapsedRatio.compareTo(BigDecimal.ZERO) > 0) {
                // 完成度/时间消耗比，与 SPI 同阈值口径
                BigDecimal ratio = BigDecimal.valueOf(progress).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)
                        .divide(elapsedRatio, 4, RoundingMode.HALF_UP);
                metrics.put("progressTimeRatio", ratio);
                if (ratio.compareTo(SPI_YELLOW) < 0) {
                    level = "red";
                    reasons.add("进度 " + progress + "% 明显落后时间消耗 " + elapsedRatio.movePointRight(2).setScale(0, RoundingMode.HALF_UP) + "%");
                } else if (ratio.compareTo(SPI_GREEN) < 0) {
                    level = "yellow";
                    reasons.add("进度 " + progress + "% 略落后时间消耗");
                } else {
                    reasons.add("进度与时间消耗匹配");
                }
            }
        } else {
            reasons.add("无 SPI 与有效排期，进度维默认绿");
        }
        // 里程碑滑期：基线结束（缺省计划结束）对比实际结束（未完成用今日）
        int slipDays = 0;
        for (PmTask t : tasks) {
            if (!"1".equals(t.getIsMilestone())) {
                continue;
            }
            LocalDate base = t.getBaselineEnd() != null ? t.getBaselineEnd() : t.getPlannedEnd();
            if (base == null) {
                continue;
            }
            LocalDate ref;
            if (t.getActualEnd() != null) {
                ref = t.getActualEnd().toLocalDate();
            } else if ("done".equals(t.getStatusCategory()) || "closed".equals(t.getStatusCategory())) {
                continue;
            } else {
                ref = today;
            }
            if (ref.isAfter(base)) {
                slipDays = Math.max(slipDays, (int) ChronoUnit.DAYS.between(base, ref));
            }
        }
        metrics.put("milestoneSlipDays", slipDays);
        if (slipDays > 7) {
            level = worse(level, "red");
            reasons.add("里程碑最大滑期 " + slipDays + " 天 > 7");
        } else if (slipDays >= 4) {
            level = worse(level, "yellow");
            reasons.add("里程碑最大滑期 " + slipDays + " 天（4–7）");
        }
        return dimension("schedule", level, String.join("；", reasons), metrics);
    }

    /** 成本维：CPI 分档 + EAC 超 BAC 10% 直接红 */
    private Map<String, Object> costDimension(EvmCalculator.Evm evm) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        if (evm == null || evm.bac() == null || evm.bac().compareTo(BigDecimal.ZERO) <= 0) {
            return dimension("cost", "green", "未设预算，成本维不参与评估", metrics);
        }
        metrics.put("bac", evm.bac());
        metrics.put("ac", evm.ac());
        metrics.put("cpi", evm.cpi());
        metrics.put("eac", evm.eac());
        String level = "green";
        List<String> reasons = new ArrayList<>();
        BigDecimal cpi = evm.cpi();
        if (cpi == null) {
            reasons.add("尚无实际成本，CPI 暂不可算");
        } else if (cpi.compareTo(CPI_YELLOW) < 0) {
            level = "red";
            reasons.add("CPI " + cpi.toPlainString() + " < 0.8，成本严重超支");
        } else if (cpi.compareTo(CPI_GREEN) < 0) {
            level = "yellow";
            reasons.add("CPI " + cpi.toPlainString() + " 处于 0.8–0.95，成本偏高");
        } else {
            reasons.add("CPI " + cpi.toPlainString() + " ≥ 0.95");
        }
        if (evm.eac() != null && evm.eac().compareTo(evm.bac().multiply(new BigDecimal("1.1"))) > 0) {
            level = worse(level, "red");
            reasons.add("EAC " + evm.eac().toPlainString() + " 超 BAC 10% 以上");
        }
        return dimension("cost", level, String.join("；", reasons), metrics);
    }

    /** 风险维：开放风险 score≥15 至少黄；高分且无应对任务红 */
    private Map<String, Object> riskDimension(List<PmRisk> risks) {
        int open = 0;
        int high = 0;
        int unmitigated = 0;
        int maxScore = 0;
        for (PmRisk r : risks) {
            if (!"open".equals(r.getStatus())) {
                continue;
            }
            open++;
            int score = r.getScore() != null ? r.getScore()
                    : (r.getProbability() == null || r.getImpact() == null ? 0 : r.getProbability() * r.getImpact());
            maxScore = Math.max(maxScore, score);
            if (score >= 15) {
                high++;
                if (r.getResponseTaskId() == null) {
                    unmitigated++;
                }
            }
        }
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("openCount", open);
        metrics.put("highCount", high);
        metrics.put("unmitigatedCount", unmitigated);
        metrics.put("maxScore", maxScore);
        String level;
        String reason;
        if (unmitigated > 0) {
            level = "red";
            reason = unmitigated + " 个高分风险（score≥15）无应对任务";
        } else if (high > 0) {
            level = "yellow";
            reason = high + " 个开放风险 score≥15（已有应对任务）";
        } else {
            level = "green";
            reason = open == 0 ? "无开放风险" : "开放风险均在阈值内（最高 " + maxScore + " 分）";
        }
        return dimension("risk", level, reason, metrics);
    }

    /** 问题维：P0 超期红 / P1 超期黄（open/in_progress 且 target_date 已过） */
    private Map<String, Object> issueDimension(List<PmIssue> issues, LocalDate today) {
        int overdueP0 = 0;
        int overdueP1 = 0;
        for (PmIssue i : issues) {
            if (!"open".equals(i.getStatus()) && !"in_progress".equals(i.getStatus())) {
                continue;
            }
            if (i.getTargetDate() == null || !i.getTargetDate().isBefore(today)) {
                continue;
            }
            if ("P0".equals(i.getPriority())) {
                overdueP0++;
            } else if ("P1".equals(i.getPriority())) {
                overdueP1++;
            }
        }
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("overdueP0", overdueP0);
        metrics.put("overdueP1", overdueP1);
        String level;
        String reason;
        if (overdueP0 > 0) {
            level = "red";
            reason = overdueP0 + " 个 P0 问题超过目标日期未解决";
        } else if (overdueP1 > 0) {
            level = "yellow";
            reason = overdueP1 + " 个 P1 问题超过目标日期未解决";
        } else {
            level = "green";
            reason = "无 P0/P1 超期问题";
        }
        return dimension("issue", level, reason, metrics);
    }

    private Map<String, Object> dimension(String dim, String level, String reason, Map<String, Object> metrics) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dim", dim);
        m.put("level", level);
        m.put("reason", reason);
        m.put("metrics", metrics);
        return m;
    }

    private String worse(String a, String b) {
        return rank(a) >= rank(b) ? a : b;
    }

    private int rank(String level) {
        return "red".equals(level) ? 2 : "yellow".equals(level) ? 1 : 0;
    }
}