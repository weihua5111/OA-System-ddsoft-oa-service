package org.flowengine.pm.domain.service;

import org.flowengine.pm.domain.model.entity.PmTask;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 进度汇总（20261127-chenweihua）
 * <p>
 * 口径定死：只汇总叶子；权重=预估工时（全 0 退化等权）；父进度=Σ(w×p)/Σw。
 * 摘要任务日期=子任务包络（min 开始/max 结束），禁直接编辑。
 */
public class ProgressRollup {

    public record Rollup(Map<Long, Integer> progress, Map<Long, java.time.LocalDate> envelopeStart,
                         Map<Long, java.time.LocalDate> envelopeEnd, int projectProgress) {
    }

    public Rollup rollup(List<PmTask> tasks) {
        Map<Long, List<PmTask>> children = new HashMap<>();
        List<PmTask> leaves = new ArrayList<>();
        Map<Long, PmTask> byId = new HashMap<>();
        for (PmTask t : tasks) {
            byId.put(t.getId(), t);
        }
        for (PmTask t : tasks) {
            if (t.getParentId() != null && byId.containsKey(t.getParentId())) {
                children.computeIfAbsent(t.getParentId(), k -> new ArrayList<>()).add(t);
            }
        }
        for (PmTask t : tasks) {
            if (!children.containsKey(t.getId())) {
                leaves.add(t);
            }
        }
        Map<Long, Integer> progress = new HashMap<>();
        Map<Long, java.time.LocalDate> envStart = new HashMap<>();
        Map<Long, java.time.LocalDate> envEnd = new HashMap<>();
        for (PmTask t : tasks) {
            if (!children.containsKey(t.getId())) {
                progress.put(t.getId(), t.getProgress() == null ? 0 : t.getProgress());
            }
        }
        // 自底向上：按 level 降序处理摘要
        List<PmTask> summaries = tasks.stream().filter(t -> children.containsKey(t.getId()))
                .sorted((a, b) -> Integer.compare(b.getLevel() == null ? 0 : b.getLevel(), a.getLevel() == null ? 0 : a.getLevel()))
                .toList();
        for (PmTask s : summaries) {
            List<PmTask> direct = children.get(s.getId());
            // 权重取子树叶子估时合计，避免父子重复计入
            BigDecimal weightSum = BigDecimal.ZERO;
            BigDecimal weighted = BigDecimal.ZERO;
            java.time.LocalDate minStart = null;
            java.time.LocalDate maxEnd = null;
            for (PmTask c : direct) {
                List<PmTask> subLeaves = leavesOf(c.getId(), children, byId);
                for (PmTask leaf : subLeaves) {
                    BigDecimal w = leaf.getEstimatedHours() == null ? BigDecimal.ZERO : leaf.getEstimatedHours();
                    weightSum = weightSum.add(w);
                    weighted = weighted.add(w.multiply(BigDecimal.valueOf(progress.getOrDefault(leaf.getId(), 0))));
                    if (leaf.getPlannedStart() != null && (minStart == null || leaf.getPlannedStart().isBefore(minStart))) {
                        minStart = leaf.getPlannedStart();
                    }
                    if (leaf.getPlannedEnd() != null && (maxEnd == null || leaf.getPlannedEnd().isAfter(maxEnd))) {
                        maxEnd = leaf.getPlannedEnd();
                    }
                }
            }
            int p;
            if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
                p = direct.isEmpty() ? 0 : direct.stream().mapToInt(c -> progress.getOrDefault(c.getId(), 0)).sum() / direct.size();
            } else {
                p = weighted.divide(weightSum, 0, RoundingMode.HALF_UP).intValue();
            }
            progress.put(s.getId(), p);
            if (minStart != null) {
                envStart.put(s.getId(), minStart);
            }
            if (maxEnd != null) {
                envEnd.put(s.getId(), maxEnd);
            }
        }
        BigDecimal totalW = BigDecimal.ZERO;
        BigDecimal totalWeighted = BigDecimal.ZERO;
        for (PmTask leaf : leaves) {
            BigDecimal w = leaf.getEstimatedHours() == null ? BigDecimal.ZERO : leaf.getEstimatedHours();
            totalW = totalW.add(w);
            totalWeighted = totalWeighted.add(w.multiply(BigDecimal.valueOf(leaf.getProgress() == null ? 0 : leaf.getProgress())));
        }
        int projectProgress;
        if (totalW.compareTo(BigDecimal.ZERO) == 0) {
            projectProgress = leaves.isEmpty() ? 0 : leaves.stream().mapToInt(t -> t.getProgress() == null ? 0 : t.getProgress()).sum() / leaves.size();
        } else {
            projectProgress = totalWeighted.divide(totalW, 0, RoundingMode.HALF_UP).intValue();
        }
        return new Rollup(progress, envStart, envEnd, projectProgress);
    }

    private List<PmTask> leavesOf(Long id, Map<Long, List<PmTask>> children, Map<Long, PmTask> byId) {
        List<PmTask> out = new ArrayList<>();
        collectLeaves(id, children, byId, out);
        return out;
    }

    private void collectLeaves(Long id, Map<Long, List<PmTask>> children, Map<Long, PmTask> byId, List<PmTask> out) {
        List<PmTask> cs = children.get(id);
        if (cs == null || cs.isEmpty()) {
            PmTask t = byId.get(id);
            if (t != null) {
                out.add(t);
            }
            return;
        }
        for (PmTask c : cs) {
            collectLeaves(c.getId(), children, byId, out);
        }
    }
}