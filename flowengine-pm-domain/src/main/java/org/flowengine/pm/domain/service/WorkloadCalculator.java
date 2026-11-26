package org.flowengine.pm.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 资源负载与浮动内平衡（20261127-chenweihua）
 * <p>
 * 负载=Σ任务剩余工时按计划区间工作日日均摊；容量=周工时/5−请假；
 * 利用率 >100% 红 / 85–100% 黄 / <60% 闲置。平衡只延后总浮动>0 的非关键任务，
 * 不推迟项目完工日（关键任务不动），预览 diff 后由调用方批量应用。
 */
public class WorkloadCalculator {

    public record Assign(long taskId, long userId, LocalDate start, LocalDate end, BigDecimal remainingHours,
                         String priority, int totalFloat) {
    }

    public record DayLoad(LocalDate date, BigDecimal load, BigDecimal capacity, String level) {
    }

    public record Shift(long taskId, LocalDate newStart, LocalDate newEnd) {
    }

    private final ScheduleEngine calendar;

    public WorkloadCalculator(Set<LocalDate> holidays) {
        this.calendar = new ScheduleEngine(holidays);
    }

    public Map<Long, List<DayLoad>> dailyLoads(List<Assign> assigns, Map<Long, BigDecimal> weeklyHours,
                                               Map<Long, Map<LocalDate, BigDecimal>> leave,
                                               LocalDate from, LocalDate to) {
        Map<Long, Map<LocalDate, BigDecimal>> loads = new HashMap<>();
        for (Assign a : assigns) {
            if (a.start() == null || a.end() == null || a.remainingHours() == null
                    || a.remainingHours().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            List<LocalDate> days = workDays(a.start(), a.end());
            if (days.isEmpty()) {
                continue;
            }
            BigDecimal perDay = a.remainingHours().divide(BigDecimal.valueOf(days.size()), 4, RoundingMode.HALF_UP);
            for (LocalDate d : days) {
                if (d.isBefore(from) || d.isAfter(to)) {
                    continue;
                }
                loads.computeIfAbsent(a.userId(), k -> new HashMap<>()).merge(d, perDay, BigDecimal::add);
            }
        }
        Map<Long, List<DayLoad>> out = new HashMap<>();
        for (Long userId : loads.keySet()) {
            out.put(userId, dayLoads(userId, loads.get(userId), weeklyHours, leave, from, to));
        }
        return out;
    }

    private List<DayLoad> dayLoads(Long userId, Map<LocalDate, BigDecimal> loadMap, Map<Long, BigDecimal> weeklyHours,
                                   Map<Long, Map<LocalDate, BigDecimal>> leave, LocalDate from, LocalDate to) {
        BigDecimal weekly = weeklyHours.getOrDefault(userId, BigDecimal.valueOf(40));
        BigDecimal dailyCap = weekly.divide(BigDecimal.valueOf(5), 4, RoundingMode.HALF_UP);
        Map<LocalDate, BigDecimal> userLeave = leave.getOrDefault(userId, Map.of());
        List<DayLoad> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (!calendar.isWorkDay(d)) {
                continue;
            }
            BigDecimal cap = dailyCap.subtract(userLeave.getOrDefault(d, BigDecimal.ZERO)).max(BigDecimal.ZERO);
            BigDecimal load = loadMap.getOrDefault(d, BigDecimal.ZERO);
            String level;
            if (cap.compareTo(BigDecimal.ZERO) == 0) {
                level = load.compareTo(BigDecimal.ZERO) > 0 ? "red" : "idle";
            } else {
                BigDecimal util = load.divide(cap, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100));
                level = util.compareTo(BigDecimal.valueOf(100)) > 0 ? "red"
                        : util.compareTo(BigDecimal.valueOf(85)) >= 0 ? "yellow"
                        : util.compareTo(BigDecimal.valueOf(60)) < 0 ? "idle" : "green";
            }
            out.add(new DayLoad(d, load.setScale(2, RoundingMode.HALF_UP), cap.setScale(2, RoundingMode.HALF_UP), level));
        }
        return out;
    }

    /**
     * 浮动内平衡预览：对过载日，按优先级降序（P3 先动）把可移动任务后移 1 个工作日，
     * 移动次数不超过其总浮动；关键任务（浮动 0）不动。
     */
    public List<Shift> levelPreview(List<Assign> assigns, Map<Long, BigDecimal> weeklyHours,
                                    Map<Long, Map<LocalDate, BigDecimal>> leave, LocalDate from, LocalDate to) {
        List<Assign> mutable = new ArrayList<>(assigns);
        List<Shift> shifts = new ArrayList<>();
        for (int round = 0; round < 100; round++) {
            Map<Long, List<DayLoad>> loads = dailyLoads(mutable, weeklyHours, leave, from, to);
            Long overUser = null;
            LocalDate overDay = null;
            outer:
            for (Map.Entry<Long, List<DayLoad>> e : loads.entrySet()) {
                for (DayLoad dl : e.getValue()) {
                    if ("red".equals(dl.level())) {
                        overUser = e.getKey();
                        overDay = dl.date();
                        break outer;
                    }
                }
            }
            if (overUser == null) {
                break;
            }
            final LocalDate day = overDay;
            final Long user = overUser;
            Assign candidate = mutable.stream()
                    .filter(a -> a.userId() == user && a.totalFloat() > 0 && covers(a, day))
                    .sorted((a, b) -> priorityRank(b.priority()) - priorityRank(a.priority()))
                    .findFirst().orElse(null);
            if (candidate == null) {
                break;
            }
            LocalDate newStart = calendar.addWorkDays(candidate.start(), 1);
            LocalDate newEnd = calendar.addWorkDays(candidate.end(), 1);
            int idx = mutable.indexOf(candidate);
            mutable.set(idx, new Assign(candidate.taskId(), candidate.userId(), newStart, newEnd,
                    candidate.remainingHours(), candidate.priority(), candidate.totalFloat() - 1));
            shifts.add(new Shift(candidate.taskId(), newStart, newEnd));
        }
        return shifts;
    }

    private boolean covers(Assign a, LocalDate day) {
        return a.start() != null && a.end() != null && !day.isBefore(a.start()) && !day.isAfter(a.end())
                && calendar.isWorkDay(day);
    }

    private int priorityRank(String p) {
        if (p == null) {
            return 2;
        }
        return switch (p) {
            case "P0" -> 0;
            case "P1" -> 1;
            case "P3" -> 3;
            default -> 2;
        };
    }

    private List<LocalDate> workDays(LocalDate from, LocalDate to) {
        List<LocalDate> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (calendar.isWorkDay(d)) {
                out.add(d);
            }
        }
        return out;
    }
}