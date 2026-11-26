package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmDailySnapshotRepository;
import org.flowengine.pm.domain.repository.PmIterationRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 迭代应用服务（20261127-chenweihua，B5 契约 05 §9）
 * <p>
 * 三态 planning→active→closed；同项目仅一个 active；关闭时未完成项必须显式去向（待办/转迭代），
 * 关闭后只读。燃尽读每日快照 + 今日实时值，理想线按容量线性递减。
 */
@Service
@RequiredArgsConstructor
public class PmIterationApplicationService {

    private final PmIterationRepository iterationRepository;
    private final PmTaskRepository taskRepository;
    private final PmDailySnapshotRepository dailySnapshotRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;

    public List<PmIteration> list(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmIteration> w = new LambdaQueryWrapper<>();
        w.eq(PmIteration::getProjectId, projectId);
        w.orderByAsc(PmIteration::getStartDate).orderByAsc(PmIteration::getCreateTime);
        return iterationRepository.selectList(w);
    }

    private PmIteration getExisting(Long id) {
        PmIteration it = iterationRepository.selectById(id);
        if (it == null) {
            throw new ServiceException("迭代不存在或已被删除");
        }
        return it;
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && !end.isAfter(start)) {
            throw new ServiceException("结束日期必须晚于开始日期");
        }
    }

    private void validateCapacity(BigDecimal points, BigDecimal hours) {
        if (points != null && points.signum() < 0) {
            throw new ServiceException("容量点数不能为负数");
        }
        if (hours != null && hours.signum() < 0) {
            throw new ServiceException("容量工时不能为负数");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmIteration entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("请选择所属项目");
        }
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("迭代名称不能为空");
        }
        validateDates(entity.getStartDate(), entity.getEndDate());
        validateCapacity(entity.getCapacityPoints(), entity.getCapacityHours());
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "iteration:manage");
        entity.setStatus("planning");
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        iterationRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "iteration", entity.getId(), "create", null);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmIteration entity) {
        PmIteration existing = getExisting(entity.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "iteration:manage");
        if ("closed".equals(existing.getStatus())) {
            throw new ServiceException("迭代已关闭，只读不可修改");
        }
        // 部分更新时用库中值补齐后再校验起止关系
        LocalDate start = entity.getStartDate() != null ? entity.getStartDate() : existing.getStartDate();
        LocalDate end = entity.getEndDate() != null ? entity.getEndDate() : existing.getEndDate();
        validateDates(start, end);
        validateCapacity(entity.getCapacityPoints(), entity.getCapacityHours());
        PmIteration patch = new PmIteration();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setGoal(entity.getGoal());
        patch.setStartDate(entity.getStartDate());
        patch.setEndDate(entity.getEndDate());
        patch.setCapacityPoints(entity.getCapacityPoints());
        patch.setCapacityHours(entity.getCapacityHours());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        PmActivityRecorder.addIfChanged(diffs, "startDate", existing.getStartDate(), entity.getStartDate());
        PmActivityRecorder.addIfChanged(diffs, "endDate", existing.getEndDate(), entity.getEndDate());
        PmActivityRecorder.addIfChanged(diffs, "capacityPoints", existing.getCapacityPoints(), entity.getCapacityPoints());
        PmActivityRecorder.addIfChanged(diffs, "capacityHours", existing.getCapacityHours(), entity.getCapacityHours());
        int rows = iterationRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "迭代已被其他人修改，请刷新后重试" : "迭代不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        activityRecorder.record(existing.getProjectId(), "iteration", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void start(Long id) {
        PmIteration it = getExisting(id);
        permission.requireWritable(it.getProjectId());
        permission.require(it.getProjectId(), "iteration:manage");
        if (!"planning".equals(it.getStatus())) {
            throw new ServiceException("只有规划中的迭代可启动");
        }
        LambdaQueryWrapper<PmIteration> aw = new LambdaQueryWrapper<>();
        aw.eq(PmIteration::getProjectId, it.getProjectId()).eq(PmIteration::getStatus, "active");
        if (iterationRepository.selectCount(aw) > 0) {
            throw new ServiceException("项目已有进行中的迭代，请先关闭后再启动");
        }
        PmIteration patch = new PmIteration();
        patch.setId(id);
        patch.setStatus("active");
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = iterationRepository.updateWithVersion(patch, it.getVersion());
        if (rows == 0) {
            throw new ServiceException("迭代已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(it.getProjectId(), "iteration", id, "start",
                List.of(PmActivityRecorder.diff("status", it.getStatus(), "active")));
    }

    /** 关闭：未完成项必须显式去向——backlog 清空迭代归属 / iteration 转指定非关闭迭代，否则拒绝 */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id, String unfinishedTarget, Long targetIterationId) {
        PmIteration it = getExisting(id);
        permission.requireWritable(it.getProjectId());
        permission.require(it.getProjectId(), "iteration:manage");
        if (!"active".equals(it.getStatus())) {
            throw new ServiceException("只有进行中的迭代可关闭");
        }
        LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
        tw.select(PmTask::getId, PmTask::getStatusCategory);
        tw.eq(PmTask::getIterationId, id);
        // statusCategory 可能为 null，SQL notIn 会漏掉 NULL 行，故内存判定
        List<Long> unfinishedIds = taskRepository.selectList(tw).stream()
                .filter(t -> !"done".equals(t.getStatusCategory()) && !"closed".equals(t.getStatusCategory()))
                .map(PmTask::getId).toList();
        if (!unfinishedIds.isEmpty()) {
            if ("backlog".equals(unfinishedTarget)) {
                taskRepository.reassignIteration(unfinishedIds, null, LoginHelper.getUserIdStr());
            } else if ("iteration".equals(unfinishedTarget)) {
                if (targetIterationId == null) {
                    throw new ServiceException("请选择转入的目标迭代");
                }
                if (targetIterationId.equals(id)) {
                    throw new ServiceException("目标迭代不能是当前关闭的迭代");
                }
                PmIteration target = iterationRepository.selectById(targetIterationId);
                if (target == null || !it.getProjectId().equals(target.getProjectId())) {
                    throw new ServiceException("目标迭代不存在或不属于本项目");
                }
                if ("closed".equals(target.getStatus())) {
                    throw new ServiceException("目标迭代已关闭，不能转入");
                }
                taskRepository.reassignIteration(unfinishedIds, targetIterationId, LoginHelper.getUserIdStr());
            } else {
                throw new ServiceException("迭代还有 " + unfinishedIds.size()
                        + " 个未完成项，请选择移回待办（backlog）或转入其他迭代（iteration）");
            }
        }
        PmIteration patch = new PmIteration();
        patch.setId(id);
        patch.setStatus("closed");
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = iterationRepository.updateWithVersion(patch, it.getVersion());
        if (rows == 0) {
            throw new ServiceException("迭代已被其他人修改，请刷新后重试", 409);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        diffs.add(PmActivityRecorder.diff("status", it.getStatus(), "closed"));
        if (!unfinishedIds.isEmpty()) {
            diffs.add(PmActivityRecorder.diff("unfinishedCount", unfinishedIds.size(), unfinishedTarget));
        }
        activityRecorder.record(it.getProjectId(), "iteration", id, "close", diffs);
    }

    /** 燃尽：历史读每日快照，今日用任务实时合计补点；理想线从容量线性递减到 0 */
    public Map<String, Object> burndown(Long id) {
        PmIteration it = getExisting(id);
        permission.requireView(it.getProjectId());
        LambdaQueryWrapper<PmDailySnapshot> sw = new LambdaQueryWrapper<>();
        sw.select(PmDailySnapshot::getSnapshotDate, PmDailySnapshot::getRemainingHours, PmDailySnapshot::getRemainingPoints);
        sw.eq(PmDailySnapshot::getIterationId, id);
        sw.orderByAsc(PmDailySnapshot::getSnapshotDate);
        Map<LocalDate, Map<String, Object>> byDate = new LinkedHashMap<>();
        for (PmDailySnapshot s : dailySnapshotRepository.selectList(sw)) {
            if (s.getSnapshotDate() == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", s.getSnapshotDate().toString());
            row.put("remainingHours", s.getRemainingHours() == null ? BigDecimal.ZERO : s.getRemainingHours());
            row.put("remainingPoints", s.getRemainingPoints() == null ? BigDecimal.ZERO : s.getRemainingPoints());
            byDate.put(s.getSnapshotDate(), row);
        }
        LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
        tw.select(PmTask::getStatusCategory, PmTask::getRemainingHours, PmTask::getStoryPoints);
        tw.eq(PmTask::getIterationId, id);
        BigDecimal remainingHours = BigDecimal.ZERO;
        BigDecimal remainingPoints = BigDecimal.ZERO;
        for (PmTask t : taskRepository.selectList(tw)) {
            if ("done".equals(t.getStatusCategory()) || "closed".equals(t.getStatusCategory())) {
                continue;
            }
            if (t.getRemainingHours() != null) {
                remainingHours = remainingHours.add(t.getRemainingHours());
            }
            if (t.getStoryPoints() != null) {
                remainingPoints = remainingPoints.add(t.getStoryPoints());
            }
        }
        LocalDate today = LocalDate.now();
        Map<String, Object> todayRow = new LinkedHashMap<>();
        todayRow.put("date", today.toString());
        todayRow.put("remainingHours", remainingHours);
        todayRow.put("remainingPoints", remainingPoints);
        // 今日实时值覆盖快照（快照任务通常凌晨生成，白天已过时）
        byDate.put(today, todayRow);

        BigDecimal capacity = it.getCapacityPoints() != null && it.getCapacityPoints().signum() > 0
                ? it.getCapacityPoints()
                : (it.getCapacityHours() == null ? BigDecimal.ZERO : it.getCapacityHours());
        List<Map<String, Object>> ideal = new ArrayList<>();
        if (it.getStartDate() != null && it.getEndDate() != null && it.getEndDate().isAfter(it.getStartDate())) {
            long totalDays = ChronoUnit.DAYS.between(it.getStartDate(), it.getEndDate());
            for (long i = 0; i <= totalDays; i++) {
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("date", it.getStartDate().plusDays(i).toString());
                point.put("remaining", capacity.multiply(BigDecimal.valueOf(totalDays - i))
                        .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP));
                ideal.add(point);
            }
        }
        Map<String, Object> out = new HashMap<>();
        out.put("snapshots", new ArrayList<>(byDate.values()));
        out.put("ideal", ideal);
        out.put("capacity", capacity);
        return out;
    }

    /** 速率：近 3 个已关闭迭代，各自任务已完成（done/closed）故事点合计 + 平均 */
    public Map<String, Object> velocity(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmIteration> iw = new LambdaQueryWrapper<>();
        iw.eq(PmIteration::getProjectId, projectId).eq(PmIteration::getStatus, "closed");
        // 关闭动作必写 updateTime，按其实序即“最近关闭”
        iw.orderByDesc(PmIteration::getUpdateTime);
        iw.last("LIMIT 3");
        List<PmIteration> closed = iterationRepository.selectList(iw);
        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        if (!closed.isEmpty()) {
            List<Long> iterationIds = closed.stream().map(PmIteration::getId).toList();
            LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
            tw.select(PmTask::getIterationId, PmTask::getStoryPoints);
            tw.in(PmTask::getIterationId, iterationIds);
            tw.in(PmTask::getStatusCategory, List.of("done", "closed"));
            Map<Long, BigDecimal> pointsByIteration = new HashMap<>();
            for (PmTask t : taskRepository.selectList(tw)) {
                if (t.getStoryPoints() != null) {
                    pointsByIteration.merge(t.getIterationId(), t.getStoryPoints(), BigDecimal::add);
                }
            }
            for (PmIteration it : closed) {
                BigDecimal points = pointsByIteration.getOrDefault(it.getId(), BigDecimal.ZERO);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("iterationId", String.valueOf(it.getId()));
                row.put("name", it.getName());
                row.put("completedPoints", points);
                items.add(row);
                total = total.add(points);
            }
        }
        Map<String, Object> out = new HashMap<>();
        out.put("items", items);
        out.put("average", items.isEmpty() ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(items.size()), 1, RoundingMode.HALF_UP));
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的迭代");
        }
        List<PmIteration> iterations = iterationRepository.selectByIds(ids);
        for (PmIteration it : iterations) {
            permission.requireWritable(it.getProjectId());
            permission.require(it.getProjectId(), "iteration:manage");
            if (!"planning".equals(it.getStatus())) {
                throw new ServiceException("只有规划中的迭代可删除：" + it.getName());
            }
            LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
            tw.eq(PmTask::getIterationId, it.getId());
            if (taskRepository.selectCount(tw) > 0) {
                throw new ServiceException("迭代下仍有任务，请先移出后再删除：" + it.getName());
            }
        }
        iterationRepository.deleteByIds(ids);
        for (PmIteration it : iterations) {
            activityRecorder.record(it.getProjectId(), "iteration", it.getId(), "delete", null);
        }
    }
}