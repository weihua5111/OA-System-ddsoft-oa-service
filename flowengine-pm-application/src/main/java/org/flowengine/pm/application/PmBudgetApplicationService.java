package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmBaselineItemRepository;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.flowengine.pm.domain.repository.PmBudgetItemRepository;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.service.EvmCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 预算与挣值应用服务（20261127-chenweihua，B8 契约 05 §16）
 * <p>
 * BAC=Σ预算行 planned_amount；AC=Σ费用记录（含红冲负数，工时归集由 B6 写入）；
 * 任务预算权重按估时占比分摊 BAC，PV 用最新基线明细摊布、EV 用任务 progress。
 * 成本数据敏感：summary 整体仅 budget:manage 可见；items 对无权者隐藏承诺成本字段。
 * 超支只返回 needCorrectiveAction 标志+建议文案，不在此建纠偏任务——避免跨簇写任务表。
 */
@Service
@RequiredArgsConstructor
public class PmBudgetApplicationService {

    private static final List<String> SUBJECTS = List.of("labor", "material", "outsource", "travel", "other");
    /** 超支预警阈值：EAC > BAC×1.1 触发纠偏建议 */
    private static final BigDecimal OVERRUN_THRESHOLD = new BigDecimal("1.1");

    private final PmBudgetItemRepository budgetItemRepository;
    private final PmCostRecordRepository costRecordRepository;
    private final PmTaskRepository taskRepository;
    private final PmBaselineRepository baselineRepository;
    private final PmBaselineItemRepository baselineItemRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final org.flowengine.pm.domain.repository.PmDailySnapshotRepository snapshotRepository;

    public List<PmBudgetItem> items(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmBudgetItem> w = new LambdaQueryWrapper<>();
        w.eq(PmBudgetItem::getProjectId, projectId);
        w.orderByAsc(PmBudgetItem::getCreateTime);
        List<PmBudgetItem> items = budgetItemRepository.selectList(w);
        // 契约「成本字段需管理预算权限」：金额类字段对无 budget:manage 者整体遮蔽（仅出参遮蔽，不落库）
        // 20261128-chenweihua：原实现只遮 committedAmount，plannedAmount 仍外泄，等于成本口径对访客全开
        if (!permission.hasPerm(projectId, "budget:manage")) {
            items.forEach(i -> {
                i.setPlannedAmount(null);
                i.setCommittedAmount(null);
            });
        }
        return items;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmBudgetItem cmd) {
        if (cmd.getProjectId() == null) {
            throw new ServiceException("项目不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("预算行名称不能为空");
        }
        validateSubject(cmd.getSubject());
        if (cmd.getPlannedAmount() == null || cmd.getPlannedAmount().signum() < 0) {
            throw new ServiceException("计划金额不能为空且不能为负数");
        }
        validateCommitted(cmd.getCommittedAmount());
        permission.requireWritable(cmd.getProjectId());
        permission.require(cmd.getProjectId(), "budget:manage");
        PmBudgetItem entity = new PmBudgetItem();
        entity.setProjectId(cmd.getProjectId());
        entity.setSubject(cmd.getSubject());
        entity.setStageId(cmd.getStageId());
        entity.setName(cmd.getName());
        entity.setPlannedAmount(cmd.getPlannedAmount());
        entity.setCommittedAmount(cmd.getCommittedAmount());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        budgetItemRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "budget", entity.getId(), "create",
                List.of(PmActivityRecorder.diff("plannedAmount", null, entity.getPlannedAmount())));
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmBudgetItem cmd) {
        PmBudgetItem existing = requireExisting(cmd.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "budget:manage");
        if (cmd.getSubject() != null) {
            validateSubject(cmd.getSubject());
        }
        if (cmd.getPlannedAmount() != null && cmd.getPlannedAmount().signum() < 0) {
            throw new ServiceException("计划金额不能为负数");
        }
        validateCommitted(cmd.getCommittedAmount());
        // patch 只 set 允许改的字段：projectId 归属不可改
        PmBudgetItem patch = new PmBudgetItem();
        patch.setId(existing.getId());
        patch.setSubject(cmd.getSubject());
        patch.setStageId(cmd.getStageId());
        patch.setName(cmd.getName());
        patch.setPlannedAmount(cmd.getPlannedAmount());
        patch.setCommittedAmount(cmd.getCommittedAmount());
        patch.setRemark(cmd.getRemark());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = budgetItemRepository.updateWithVersion(patch, cmd.getVersion());
        if (rows == 0) {
            if (cmd.getVersion() != null) {
                throw new ServiceException("预算行已被其他人修改，请刷新后重试", 409);
            }
            throw new ServiceException("预算行不存在或已被删除");
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "subject", existing.getSubject(),
                cmd.getSubject() != null ? cmd.getSubject() : existing.getSubject());
        PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(),
                cmd.getName() != null ? cmd.getName() : existing.getName());
        PmActivityRecorder.addIfChanged(diffs, "plannedAmount", existing.getPlannedAmount(),
                cmd.getPlannedAmount() != null ? cmd.getPlannedAmount() : existing.getPlannedAmount());
        PmActivityRecorder.addIfChanged(diffs, "committedAmount", existing.getCommittedAmount(),
                cmd.getCommittedAmount() != null ? cmd.getCommittedAmount() : existing.getCommittedAmount());
        activityRecorder.record(existing.getProjectId(), "budget", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        List<PmBudgetItem> items = requireAllExist(ids, "请选择要删除的预算行", "部分预算行不存在或已被删除");
        Map<Long, Boolean> checkedProjects = new HashMap<>();
        for (PmBudgetItem i : items) {
            if (checkedProjects.putIfAbsent(i.getProjectId(), Boolean.TRUE) == null) {
                permission.requireWritable(i.getProjectId());
                permission.require(i.getProjectId(), "budget:manage");
            }
        }
        budgetItemRepository.deleteByIds(ids);
        for (PmBudgetItem i : items) {
            activityRecorder.record(i.getProjectId(), "budget", i.getId(), "delete", null);
        }
    }

    /** EVM 汇总：成本数据仅 budget:manage 可见（require 未授权抛 403 语义） */
    public Map<String, Object> summary(Long projectId, String eacMode) {
        permission.require(projectId, "budget:manage");
        boolean atypical = "atypical".equals(eacMode);
        if (StringUtils.isNotBlank(eacMode) && !atypical && !"typical".equals(eacMode)) {
            throw new ServiceException("eacMode 仅支持 typical/atypical");
        }
        List<PmBudgetItem> budgetItems = budgetItemRepository.selectByProjectId(projectId);
        BigDecimal bac = budgetItems.stream().map(i -> nz(i.getPlannedAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> out = new LinkedHashMap<>();
        if (bac.signum() == 0) {
            // 未设预算：bac=0 其余指标 null，前端显示「未设预算」，不报错
            out.put("bac", BigDecimal.ZERO);
            out.put("pv", null);
            out.put("ev", null);
            out.put("ac", null);
            out.put("spi", null);
            out.put("cpi", null);
            out.put("sv", null);
            out.put("cv", null);
            out.put("eac", null);
            out.put("committed", null);
            out.put("items", List.of());
            out.put("bySubject", List.of());
            out.put("needCorrectiveAction", false);
            out.put("correctiveSuggestion", null);
            return out;
        }
        BigDecimal committed = budgetItems.stream().map(i -> nz(i.getCommittedAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // AC 只取金额与科目两列，含红冲负数
        LambdaQueryWrapper<PmCostRecord> cw = new LambdaQueryWrapper<>();
        cw.select(PmCostRecord::getSubject, PmCostRecord::getAmount);
        cw.eq(PmCostRecord::getProjectId, projectId);
        List<PmCostRecord> costs = costRecordRepository.selectList(cw);
        BigDecimal ac = costs.stream().map(c -> nz(c.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);

        // 任务只取权重/进度所需列，避免拖回 description 大字段
        LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
        tw.select(PmTask::getId, PmTask::getEstimatedHours, PmTask::getProgress);
        tw.eq(PmTask::getProjectId, projectId);
        List<PmTask> tasks = taskRepository.selectList(tw);
        // PV 摊布依据最新基线（version_no 最大）；无基线或基线外任务 PV 计 0，由 EvmCalculator 兜底
        Map<Long, PmBaselineItem> baselineByTask = latestBaselineItems(projectId);
        BigDecimal totalHours = tasks.stream().map(t -> nz(t.getEstimatedHours()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<EvmCalculator.EvmTask> evmTasks = new ArrayList<>();
        for (PmTask t : tasks) {
            BigDecimal weight;
            if (totalHours.signum() > 0) {
                weight = nz(t.getEstimatedHours()).multiply(bac).divide(totalHours, 4, RoundingMode.HALF_UP);
            } else {
                // Σ估时=0：权重均分 BAC/任务数
                weight = bac.divide(BigDecimal.valueOf(tasks.size()), 4, RoundingMode.HALF_UP);
            }
            PmBaselineItem bi = baselineByTask.get(t.getId());
            evmTasks.add(new EvmCalculator.EvmTask(weight,
                    t.getProgress() == null ? 0 : t.getProgress(),
                    bi == null ? null : bi.getPlannedStart(),
                    bi == null ? null : bi.getPlannedEnd()));
        }
        EvmCalculator.Evm evm = new EvmCalculator().compute(bac, evmTasks, ac, LocalDate.now(), atypical);
        boolean needCorrective = evm.eac() != null
                && evm.eac().compareTo(bac.multiply(OVERRUN_THRESHOLD)) > 0;
        out.put("bac", evm.bac());
        out.put("pv", evm.pv());
        out.put("ev", evm.ev());
        out.put("ac", evm.ac());
        out.put("spi", evm.spi());
        out.put("cpi", evm.cpi());
        out.put("sv", evm.sv());
        out.put("cv", evm.cv());
        out.put("eac", evm.eac());
        out.put("committed", committed);
        out.put("items", itemRows(budgetItems));
        out.put("bySubject", subjectRows(budgetItems, costs));
        out.put("needCorrectiveAction", needCorrective);
        // 只给标志+建议，纠偏任务由调用方/后续集成创建，避免本簇跨写任务表
        out.put("correctiveSuggestion", needCorrective
                ? "预计完工成本（EAC " + evm.eac().toPlainString() + "）已超预算（BAC " + bac.toPlainString()
                        + "）10% 以上，建议发起变更纠偏：复核范围与资源投入、压缩非必要支出，必要时重设基线"
                : null);
        return out;
    }

    /** 最新基线的任务明细映射；项目无基线时返回空 Map */
    private Map<Long, PmBaselineItem> latestBaselineItems(Long projectId) {
        PmBaseline latest = baselineRepository.selectByProjectId(projectId).stream()
                .max(Comparator.comparing(b -> b.getVersionNo() == null ? 0 : b.getVersionNo()))
                .orElse(null);
        if (latest == null) {
            return Map.of();
        }
        LambdaQueryWrapper<PmBaselineItem> iw = new LambdaQueryWrapper<>();
        iw.select(PmBaselineItem::getObjectId, PmBaselineItem::getPlannedStart, PmBaselineItem::getPlannedEnd);
        iw.eq(PmBaselineItem::getBaselineId, latest.getId());
        iw.eq(PmBaselineItem::getObjectType, "task");
        Map<Long, PmBaselineItem> map = new HashMap<>();
        for (PmBaselineItem item : baselineItemRepository.selectList(iw)) {
            map.putIfAbsent(item.getObjectId(), item);
        }
        return map;
    }

    /** 关联 ID 出参一律字符串，前端雪花 ID 精度安全 */
    private List<Map<String, Object>> itemRows(List<PmBudgetItem> items) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PmBudgetItem i : items) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", String.valueOf(i.getId()));
            row.put("projectId", String.valueOf(i.getProjectId()));
            row.put("stageId", i.getStageId() == null ? null : String.valueOf(i.getStageId()));
            row.put("subject", i.getSubject());
            row.put("name", i.getName());
            row.put("plannedAmount", i.getPlannedAmount());
            row.put("committedAmount", i.getCommittedAmount());
            row.put("remark", i.getRemark());
            row.put("version", i.getVersion());
            rows.add(row);
        }
        return rows;
    }

    /** 按科目汇总：计划/承诺来自预算行，实际来自费用记录（含红冲负数）；固定五科目顺序便于前端图表 */
    private List<Map<String, Object>> subjectRows(List<PmBudgetItem> items, List<PmCostRecord> costs) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String subject : SUBJECTS) {
            BigDecimal planned = items.stream().filter(i -> subject.equals(i.getSubject()))
                    .map(i -> nz(i.getPlannedAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal committed = items.stream().filter(i -> subject.equals(i.getSubject()))
                    .map(i -> nz(i.getCommittedAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal actual = costs.stream().filter(c -> subject.equals(c.getSubject()))
                    .map(c -> nz(c.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("subject", subject);
            row.put("planned", planned);
            row.put("committed", committed);
            row.put("actual", actual);
            rows.add(row);
        }
        return rows;
    }

    private void validateSubject(String subject) {
        if (!SUBJECTS.contains(subject)) {
            throw new ServiceException("预算科目不合法，仅支持 labor/material/outsource/travel/other");
        }
    }

    private void validateCommitted(BigDecimal committed) {
        if (committed != null && committed.signum() < 0) {
            throw new ServiceException("承诺金额不能为负数");
        }
    }

    private PmBudgetItem requireExisting(Long id) {
        PmBudgetItem item = id == null ? null : budgetItemRepository.selectById(id);
        if (item == null) {
            throw new ServiceException("预算行不存在或已被删除");
        }
        return item;
    }

    private List<PmBudgetItem> requireAllExist(List<Long> ids, String emptyMsg, String missingMsg) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException(emptyMsg);
        }
        List<PmBudgetItem> items = budgetItemRepository.selectByIds(ids);
        if (items.size() != ids.stream().distinct().count()) {
            throw new ServiceException(missingMsg);
        }
        return items;
    }


    /** 20261127-chenweihua：挣值历史趋势（每日快照 PV/EV/AC），供前端三线折线 */
    public java.util.List<java.util.Map<String, Object>> evmTrend(Long projectId, LocalDate from, LocalDate to) {
        permission.requireView(projectId);
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<org.flowengine.pm.domain.model.entity.PmDailySnapshot> w =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        w.eq(org.flowengine.pm.domain.model.entity.PmDailySnapshot::getProjectId, projectId)
         .eq(org.flowengine.pm.domain.model.entity.PmDailySnapshot::getIterationId, 0L);
        if (from != null) {
            w.ge(org.flowengine.pm.domain.model.entity.PmDailySnapshot::getSnapshotDate, from);
        }
        if (to != null) {
            w.le(org.flowengine.pm.domain.model.entity.PmDailySnapshot::getSnapshotDate, to);
        }
        w.orderByAsc(org.flowengine.pm.domain.model.entity.PmDailySnapshot::getSnapshotDate);
        java.util.List<java.util.Map<String, Object>> out = new java.util.ArrayList<>();
        for (org.flowengine.pm.domain.model.entity.PmDailySnapshot snap : snapshotRepository.selectList(w)) {
            java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("date", snap.getSnapshotDate());
            row.put("pv", snap.getPv());
            row.put("ev", snap.getEv());
            row.put("ac", snap.getAc());
            out.add(row);
        }
        return out;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}