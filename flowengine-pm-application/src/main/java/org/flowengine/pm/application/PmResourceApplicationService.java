package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.application.support.PmResourceScope;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.flowengine.pm.domain.repository.PmCapacityRepository;
import org.flowengine.pm.domain.repository.PmLeaveRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.service.ScheduleEngine;
import org.flowengine.pm.domain.service.WorkloadCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 资源负载应用服务（20261127-chenweihua，B11，契约 05 §25）
 * <p>
 * 负载跨项目归集：该人全部未完成任务剩余工时按计划区间工作日日均摊。
 * 容量=周工时/5−请假；节假日取 pm_calendar。平衡仅预览+确认应用，
 * 应用带任务乐观锁，冲突逐条报告不整批回滚。
 * deptId 过滤依赖用户-部门映射（PmUserMapper），该 Mapper 不存在，入参忽略。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmResourceApplicationService {

    private static final int MAX_RANGE_DAYS = 92;
    private static final BigDecimal DEFAULT_WEEKLY_HOURS = BigDecimal.valueOf(40);

    private final PmTaskRepository taskRepository;
    private final PmCapacityRepository capacityRepository;
    private final PmLeaveRepository leaveRepository;
    private final PmCalendarRepository calendarRepository;
    private final PmPermissionChecker permission;
    private final PmResourceScope resourceScope;
    private final PmActivityRecorder activityRecorder;

    public List<Map<String, Object>> workload(List<Long> userIds, Long deptId, String dateFrom, String dateTo) {
        LocalDate from = requireDate(dateFrom, "dateFrom");
        LocalDate to = requireDate(dateTo, "dateTo");
        validateRange(from, to);
        // 全员视角：容量名单 ∪ 区间内有在办任务的成员，不能退化成「仅当前用户」
        List<Long> users = userIds == null || userIds.isEmpty()
                ? trackedUsers(from, to) : resourceScope.filterRequested(userIds);
        // 数据范围：非 superadmin 只看「我负责项目的成员 ∪ 我本人」，越界入参已在上一步拒绝
        Set<Long> allowed = resourceScope.visibleUserIds();
        if (allowed != null) {
            users = users.stream().filter(allowed::contains).toList();
        }
        List<PmTask> tasks = crossProjectTasks(users, from, to);
        Map<Long, String> names = new HashMap<>();
        for (PmTask t : tasks) {
            names.putIfAbsent(t.getAssigneeId(), t.getAssigneeName());
        }
        Map<Long, BigDecimal> weeklyHours = new HashMap<>();
        for (PmCapacity c : capacities(users)) {
            names.putIfAbsent(c.getUserId(), c.getUserName());
            if (c.getWeeklyHours() != null) {
                weeklyHours.put(c.getUserId(), c.getWeeklyHours());
            }
        }
        Map<Long, Map<LocalDate, BigDecimal>> leave = leaveMap(users, from, to);
        Set<LocalDate> holidays = holidays(from, to);
        WorkloadCalculator calculator = new WorkloadCalculator(holidays);
        Map<Long, List<WorkloadCalculator.DayLoad>> loads =
                calculator.dailyLoads(toAssigns(tasks), weeklyHours, leave, from, to);
        ScheduleEngine engine = new ScheduleEngine(holidays);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Long userId : users) {
            List<WorkloadCalculator.DayLoad> days = loads.get(userId);
            List<Map<String, Object>> dayRows = new ArrayList<>();
            BigDecimal totalLoad = BigDecimal.ZERO;
            BigDecimal totalCap = BigDecimal.ZERO;
            if (days != null) {
                for (WorkloadCalculator.DayLoad d : days) {
                    dayRows.add(dayRow(d.date(), d.load(), d.capacity(), d.level()));
                    totalLoad = totalLoad.add(d.load());
                    totalCap = totalCap.add(d.capacity());
                }
            } else {
                // 无任务成员也要给出闲置信：负载 0，容量照算
                BigDecimal dailyCap = weeklyHours.getOrDefault(userId, DEFAULT_WEEKLY_HOURS)
                        .divide(BigDecimal.valueOf(5), 4, RoundingMode.HALF_UP);
                Map<LocalDate, BigDecimal> userLeave = leave.getOrDefault(userId, Map.of());
                for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                    if (!engine.isWorkDay(d)) {
                        continue;
                    }
                    BigDecimal cap = dailyCap.subtract(userLeave.getOrDefault(d, BigDecimal.ZERO))
                            .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
                    dayRows.add(dayRow(d, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), cap, "idle"));
                    totalCap = totalCap.add(cap);
                }
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", String.valueOf(userId));
            row.put("userName", names.get(userId));
            row.put("days", dayRows);
            row.put("utilization", totalCap.signum() == 0 ? null
                    : totalLoad.multiply(BigDecimal.valueOf(100)).divide(totalCap, 1, RoundingMode.HALF_UP));
            out.add(row);
        }
        return out;
    }

    public PmCapacity capacityGet(Long userId) {
        resourceScope.requireUser(userId);
        LambdaQueryWrapper<PmCapacity> w = new LambdaQueryWrapper<>();
        w.eq(PmCapacity::getUserId, userId);
        PmCapacity existing = capacityRepository.selectList(w).stream().findFirst().orElse(null);
        if (existing != null) {
            return existing;
        }
        // 未设置返回缺省 40h（不落库），前端可直接展示默认值
        PmCapacity fallback = new PmCapacity();
        fallback.setUserId(userId);
        fallback.setWeeklyHours(DEFAULT_WEEKLY_HOURS);
        return fallback;
    }

    @Transactional(rollbackFor = Exception.class)
    public void capacityPut(PmCapacity cmd) {
        if (cmd.getUserId() == null) {
            throw new ServiceException("userId 不能为空");
        }
        resourceScope.requireUser(cmd.getUserId());
        if (cmd.getWeeklyHours() == null || cmd.getWeeklyHours().compareTo(BigDecimal.ONE) < 0
                || cmd.getWeeklyHours().compareTo(BigDecimal.valueOf(80)) > 0) {
            throw new ServiceException("周工时必须在 1–80 之间");
        }
        LambdaQueryWrapper<PmCapacity> w = new LambdaQueryWrapper<>();
        w.eq(PmCapacity::getUserId, cmd.getUserId());
        PmCapacity existing = capacityRepository.selectList(w).stream().findFirst().orElse(null);
        if (existing != null) {
            PmCapacity patch = new PmCapacity();
            patch.setId(existing.getId());
            patch.setWeeklyHours(cmd.getWeeklyHours());
            patch.setUserName(cmd.getUserName());
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            capacityRepository.updateById(patch);
            return;
        }
        PmCapacity entity = new PmCapacity();
        entity.setUserId(cmd.getUserId());
        entity.setUserName(cmd.getUserName());
        entity.setWeeklyHours(cmd.getWeeklyHours());
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        capacityRepository.insert(entity);
    }

    public List<PmLeave> leaveList(Long userId, String dateFrom, String dateTo) {
        LocalDate from = parseDate(dateFrom);
        LocalDate to = parseDate(dateTo);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ServiceException("开始日期不能晚于结束日期");
        }
        if (userId != null) {
            resourceScope.requireUser(userId);
        }
        LambdaQueryWrapper<PmLeave> w = new LambdaQueryWrapper<>();
        w.eq(userId != null, PmLeave::getUserId, userId);
        Set<Long> allowed = userId == null ? resourceScope.visibleUserIds() : null;
        if (allowed != null) {
            // 未指定成员时按数据范围收敛；空集表示看不到任何人的请假，返回空而不是全量
            if (allowed.isEmpty()) {
                return List.of();
            }
            w.in(PmLeave::getUserId, allowed);
        }
        w.ge(from != null, PmLeave::getLeaveDate, from);
        w.le(to != null, PmLeave::getLeaveDate, to);
        w.orderByAsc(PmLeave::getLeaveDate);
        return leaveRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long leavePost(PmLeave cmd) {
        if (cmd.getUserId() == null || cmd.getLeaveDate() == null) {
            throw new ServiceException("成员与请假日期不能为空");
        }
        resourceScope.requireUser(cmd.getUserId());
        if (cmd.getHours() == null || cmd.getHours().compareTo(BigDecimal.ZERO) < 0
                || cmd.getHours().compareTo(BigDecimal.valueOf(24)) > 0) {
            throw new ServiceException("请假小时数必须在 0–24 之间");
        }
        LambdaQueryWrapper<PmLeave> w = new LambdaQueryWrapper<>();
        w.eq(PmLeave::getUserId, cmd.getUserId()).eq(PmLeave::getLeaveDate, cmd.getLeaveDate());
        if (leaveRepository.selectCount(w) > 0) {
            throw new ServiceException("该成员当日已有请假记录，请先删除后再登记");
        }
        PmLeave entity = new PmLeave();
        entity.setUserId(cmd.getUserId());
        entity.setLeaveDate(cmd.getLeaveDate());
        entity.setHours(cmd.getHours());
        entity.setReason(cmd.getReason());
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        leaveRepository.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void leaveDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的请假记录");
        }
        LambdaQueryWrapper<PmLeave> w = new LambdaQueryWrapper<>();
        w.in(PmLeave::getId, ids);
        List<Long> owners = leaveRepository.selectList(w).stream()
                .map(PmLeave::getUserId).filter(java.util.Objects::nonNull).distinct().toList();
        if (owners.size() != ids.size()) {
            throw new ServiceException("请假记录不存在或已被删除，请刷新后重试");
        }
        owners.forEach(resourceScope::requireUser);
        leaveRepository.deleteByIds(ids);
    }

    public List<PmCalendar> calendar(Integer year) {
        int y = year == null ? LocalDate.now().getYear() : year;
        if (y < 1970 || y > 2100) {
            throw new ServiceException("年份超出支持范围（1970–2100）");
        }
        LambdaQueryWrapper<PmCalendar> w = new LambdaQueryWrapper<>();
        w.ge(PmCalendar::getCalDate, LocalDate.of(y, 1, 1));
        w.le(PmCalendar::getCalDate, LocalDate.of(y, 12, 31));
        w.orderByAsc(PmCalendar::getCalDate);
        return calendarRepository.selectList(w);
    }

    /** 浮动内平衡预览：同一任务多轮后移只保留最终位置，old 取库内现值 */
    public List<Map<String, Object>> levelPreview(Long userId, String dateFrom, String dateTo) {
        LocalDate from = requireDate(dateFrom, "dateFrom");
        LocalDate to = requireDate(dateTo, "dateTo");
        validateRange(from, to);
        resourceScope.requireUser(userId);
        List<PmTask> tasks = crossProjectTasks(List.of(userId), from, to);
        if (tasks.isEmpty()) {
            return List.of();
        }
        WorkloadCalculator calculator = new WorkloadCalculator(holidays(from, to));
        List<WorkloadCalculator.Shift> shifts = calculator.levelPreview(toAssigns(tasks),
                weeklyHours(List.of(userId)), leaveMap(List.of(userId), from, to), from, to);
        Map<Long, PmTask> taskById = new HashMap<>();
        for (PmTask t : tasks) {
            taskById.put(t.getId(), t);
        }
        Map<Long, WorkloadCalculator.Shift> finalShifts = new LinkedHashMap<>();
        for (WorkloadCalculator.Shift s : shifts) {
            finalShifts.put(s.taskId(), s);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (WorkloadCalculator.Shift s : finalShifts.values()) {
            PmTask t = taskById.get(s.taskId());
            if (t == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("taskId", String.valueOf(s.taskId()));
            row.put("taskCode", t.getTaskCode());
            row.put("title", t.getTitle());
            row.put("projectId", String.valueOf(t.getProjectId()));
            row.put("assigneeId", String.valueOf(t.getAssigneeId()));
            row.put("oldStart", t.getPlannedStart());
            row.put("oldEnd", t.getPlannedEnd());
            row.put("newStart", s.newStart());
            row.put("newEnd", s.newEnd());
            out.add(row);
        }
        return out;
    }

    /** 确认应用：逐条带乐观锁改期，冲突/归档等逐条报告，成功项照常提交 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> levelApply(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("shifts");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new ServiceException("请提交要应用的平衡调整清单");
        }
        List<Map<String, Object>> results = new ArrayList<>();
        int applied = 0;
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> shift)) {
                throw new ServiceException("调整清单格式错误");
            }
            Long taskId = asLong(shift.get("taskId"));
            if (taskId == null) {
                throw new ServiceException("调整清单缺少合法的 taskId");
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("taskId", String.valueOf(taskId));
            try {
                LocalDate newStart = requireDate(str(shift.get("newStart")), "newStart");
                LocalDate newEnd = requireDate(str(shift.get("newEnd")), "newEnd");
                if (newStart.isAfter(newEnd)) {
                    throw new ServiceException("新开始日期不能晚于新结束日期");
                }
                PmTask task = taskRepository.selectById(taskId);
                if (task == null) {
                    throw new ServiceException("任务不存在或已被删除");
                }
                permission.requireWritable(task.getProjectId());
                permission.require(task.getProjectId(), "task:edit");
                PmTask patch = new PmTask();
                patch.setId(taskId);
                patch.setPlannedStart(newStart);
                patch.setPlannedEnd(newEnd);
                patch.setUpdateBy(LoginHelper.getUserIdStr());
                patch.setUpdateTime(LocalDateTime.now());
                int rows = taskRepository.updateWithVersion(patch, task.getVersion());
                if (rows == 0) {
                    throw new ServiceException("任务已被其他人修改，请刷新后重试", 409);
                }
                List<Map<String, Object>> diffs = activityRecorder.newDiffs();
                PmActivityRecorder.addIfChanged(diffs, "plannedStart", task.getPlannedStart(), newStart);
                PmActivityRecorder.addIfChanged(diffs, "plannedEnd", task.getPlannedEnd(), newEnd);
                activityRecorder.record(task.getProjectId(), "task", taskId, "level_shift", diffs);
                result.put("success", true);
                result.put("newVersion", (task.getVersion() == null ? 0 : task.getVersion()) + 1);
                applied++;
            } catch (ServiceException e) {
                result.put("success", false);
                result.put("reason", e.getMessage());
            }
            results.add(result);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", list.size());
        out.put("applied", applied);
        out.put("failed", list.size() - applied);
        out.put("results", results);
        return out;
    }

    /** 全员名单：有容量设置的人 ∪ 区间内有在办任务的负责人（去重保序） */
    private List<Long> trackedUsers(LocalDate from, LocalDate to) {
        Set<Long> out = new java.util.LinkedHashSet<>();
        for (PmCapacity c : capacityRepository.selectList(new LambdaQueryWrapper<>())) {
            if (c.getUserId() != null) {
                out.add(c.getUserId());
            }
        }
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.select(PmTask::getAssigneeId);
        w.notIn(PmTask::getStatusCategory, List.of("done", "closed"));
        w.isNotNull(PmTask::getPlannedStart).isNotNull(PmTask::getPlannedEnd);
        w.le(PmTask::getPlannedStart, to).ge(PmTask::getPlannedEnd, from);
        for (PmTask t : taskRepository.selectList(w)) {
            if (t.getAssigneeId() != null) {
                out.add(t.getAssigneeId());
            }
        }
        return out.stream().limit(200).toList();
    }

    /** 跨项目未完成任务：planned 区间与查询区间相交 */
    private List<PmTask> crossProjectTasks(List<Long> users, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.select(PmTask::getId, PmTask::getProjectId, PmTask::getTaskCode, PmTask::getTitle,
                PmTask::getAssigneeId, PmTask::getAssigneeName, PmTask::getStatusCategory,
                PmTask::getPlannedStart, PmTask::getPlannedEnd, PmTask::getRemainingHours,
                PmTask::getEstimatedHours, PmTask::getPriority, PmTask::getTotalFloat);
        w.in(PmTask::getAssigneeId, users);
        w.notIn(PmTask::getStatusCategory, List.of("done", "closed"));
        w.isNotNull(PmTask::getPlannedStart).isNotNull(PmTask::getPlannedEnd);
        w.le(PmTask::getPlannedStart, to).ge(PmTask::getPlannedEnd, from);
        return taskRepository.selectList(w);
    }

    private List<WorkloadCalculator.Assign> toAssigns(List<PmTask> tasks) {
        List<WorkloadCalculator.Assign> assigns = new ArrayList<>();
        for (PmTask t : tasks) {
            BigDecimal remaining = t.getRemainingHours() != null ? t.getRemainingHours() : t.getEstimatedHours();
            assigns.add(new WorkloadCalculator.Assign(t.getId(), t.getAssigneeId(), t.getPlannedStart(),
                    t.getPlannedEnd(), remaining, t.getPriority(), t.getTotalFloat() == null ? 0 : t.getTotalFloat()));
        }
        return assigns;
    }

    private List<PmCapacity> capacities(List<Long> users) {
        LambdaQueryWrapper<PmCapacity> w = new LambdaQueryWrapper<>();
        w.in(PmCapacity::getUserId, users);
        return capacityRepository.selectList(w);
    }

    private Map<Long, BigDecimal> weeklyHours(List<Long> users) {
        Map<Long, BigDecimal> out = new HashMap<>();
        for (PmCapacity c : capacities(users)) {
            if (c.getWeeklyHours() != null) {
                out.put(c.getUserId(), c.getWeeklyHours());
            }
        }
        return out;
    }

    private Map<Long, Map<LocalDate, BigDecimal>> leaveMap(List<Long> users, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmLeave> w = new LambdaQueryWrapper<>();
        w.in(PmLeave::getUserId, users);
        w.ge(PmLeave::getLeaveDate, from).le(PmLeave::getLeaveDate, to);
        Map<Long, Map<LocalDate, BigDecimal>> out = new HashMap<>();
        for (PmLeave l : leaveRepository.selectList(w)) {
            out.computeIfAbsent(l.getUserId(), k -> new HashMap<>())
                    .merge(l.getLeaveDate(), l.getHours() == null ? BigDecimal.ZERO : l.getHours(), BigDecimal::add);
        }
        return out;
    }

    private Set<LocalDate> holidays(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmCalendar> w = new LambdaQueryWrapper<>();
        w.select(PmCalendar::getCalDate);
        w.ne(PmCalendar::getDayType, "workday");
        w.ge(PmCalendar::getCalDate, from).le(PmCalendar::getCalDate, to);
        Set<LocalDate> out = new HashSet<>();
        for (PmCalendar c : calendarRepository.selectList(w)) {
            out.add(c.getCalDate());
        }
        return out;
    }

    private Map<String, Object> dayRow(LocalDate date, BigDecimal load, BigDecimal capacity, String level) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("date", date);
        row.put("load", load);
        row.put("capacity", capacity);
        row.put("level", level);
        return row;
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new ServiceException("开始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_RANGE_DAYS) {
            throw new ServiceException("查询区间不能超过 " + MAX_RANGE_DAYS + " 天");
        }
    }

    private LocalDate requireDate(String s, String field) {
        LocalDate d = parseDate(s);
        if (d == null) {
            throw new ServiceException(field + " 不能为空");
        }
        return d;
    }

    private LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            throw new ServiceException("日期格式错误（应为 yyyy-MM-dd）：" + s);
        }
    }

    private Long asLong(Object v) {
        if (v == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}