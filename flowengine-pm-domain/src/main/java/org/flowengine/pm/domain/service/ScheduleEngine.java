package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 排期与关键路径引擎（20261127-chenweihua）
 * <p>
 * 前推法 ES/EF + 后推法 LS/LF，总浮动 = LS − ES（工作日），关键路径 = 浮动 0 的任务链。
 * 依赖语义照 MS Project：FS 完成-开始 / SS 开始-开始 / FF 完成-完成 / SF 开始-完成，lag 负值=提前量。
 * 摘要任务不参与排期（日期=子包络，由 ProgressRollup 侧计算）。
 */
public class ScheduleEngine {

    public record Dep(long pred, long succ, String type, int lag) {
    }

    public record SchedTask(long id, LocalDate plannedStart, int durationDays, String constraintType,
                            LocalDate constraintDate, boolean summary) {
    }

    public record Result(Map<Long, LocalDate> es, Map<Long, LocalDate> ef, Map<Long, LocalDate> ls,
                         Map<Long, LocalDate> lf, Map<Long, Integer> totalFloat, List<Long> criticalPath,
                         LocalDate projectForecast) {
    }

    private final Set<LocalDate> holidays;

    public ScheduleEngine(Set<LocalDate> holidays) {
        this.holidays = holidays == null ? Set.of() : holidays;
    }

    public Result schedule(List<SchedTask> tasks, List<Dep> deps) {
        List<SchedTask> active = tasks.stream().filter(t -> !t.summary()).toList();
        if (active.isEmpty()) {
            return new Result(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of(), null);
        }
        Map<Long, SchedTask> byId = new HashMap<>();
        for (SchedTask t : active) {
            byId.put(t.id(), t);
        }
        for (Dep d : deps) {
            if (d.pred() == d.succ()) {
                throw new ServiceException("任务不能依赖自身");
            }
            if (!byId.containsKey(d.pred()) || !byId.containsKey(d.succ())) {
                continue;
            }
        }
        List<Long> order = topoSort(active, deps, byId);
        LocalDate projectStart = active.stream().map(SchedTask::plannedStart)
                .filter(java.util.Objects::nonNull).min(LocalDate::compareTo).orElse(LocalDate.now());

        Map<Long, LocalDate> es = new HashMap<>();
        Map<Long, LocalDate> ef = new HashMap<>();
        for (Long id : order) {
            SchedTask t = byId.get(id);
            LocalDate earliest = projectStart;
            if (t.plannedStart() != null && t.plannedStart().isAfter(earliest)) {
                earliest = t.plannedStart();
            }
            if ("net".equals(t.constraintType()) && t.constraintDate() != null && t.constraintDate().isAfter(earliest)) {
                earliest = t.constraintDate();
            }
            if ("mso".equals(t.constraintType()) && t.constraintDate() != null) {
                earliest = t.constraintDate();
            }
            for (Dep d : deps) {
                if (d.succ() != id || !es.containsKey(d.pred())) {
                    continue;
                }
                LocalDate bound = depBound(d, es.get(d.pred()), ef.get(d.pred()), dur(t));
                if (bound.isAfter(earliest)) {
                    earliest = bound;
                }
            }
            es.put(id, earliest);
            ef.put(id, addWorkDays(earliest, Math.max(dur(t), 1) - 1));
        }

        LocalDate projectEnd = ef.values().stream().max(LocalDate::compareTo).orElse(projectStart);
        Map<Long, LocalDate> lf = new HashMap<>();
        Map<Long, LocalDate> ls = new HashMap<>();
        List<Long> reverse = new ArrayList<>(order);
        java.util.Collections.reverse(reverse);
        for (Long id : reverse) {
            SchedTask t = byId.get(id);
            LocalDate latest = projectEnd;
            for (Dep d : deps) {
                if (d.pred() != id || !ls.containsKey(d.succ())) {
                    continue;
                }
                LocalDate bound = succLatestBound(d, ls.get(d.succ()), lf.get(d.succ()), dur(t));
                if (bound.isBefore(latest)) {
                    latest = bound;
                }
            }
            lf.put(id, latest);
            ls.put(id, subWorkDays(latest, Math.max(dur(t), 1) - 1));
        }

        Map<Long, Integer> floats = new HashMap<>();
        List<Long> critical = new ArrayList<>();
        for (Long id : order) {
            int f = workDaysBetween(es.get(id), ls.get(id));
            floats.put(id, f);
            if (f == 0) {
                critical.add(id);
            }
        }
        return new Result(es, ef, ls, lf, floats, critical, projectEnd);
    }

    private int dur(SchedTask t) {
        return Math.max(t.durationDays(), 1);
    }

    /** 后继最早开始/完成受前置约束的下界 */
    private LocalDate depBound(Dep d, LocalDate predEs, LocalDate predEf, int succDur) {
        return switch (d.type()) {
            case "SS" -> addWorkDays(predEs, d.lag());
            case "FF" -> addWorkDays(subWorkDays(predEf, succDur - 1), d.lag());
            case "SF" -> addWorkDays(subWorkDays(predEs, succDur - 1), d.lag());
            default -> addWorkDays(predEf, d.lag() + 1);
        };
    }

    /** 前置最晚完成受后继约束的上界（SS/SF 约束的是前置开始，换算回完成） */
    private LocalDate succLatestBound(Dep d, LocalDate succLs, LocalDate succLf, int predDur) {
        return switch (d.type()) {
            case "SS" -> addWorkDays(addWorkDays(succLs, -d.lag()), predDur - 1);
            case "FF" -> addWorkDays(succLf, -d.lag());
            case "SF" -> addWorkDays(addWorkDays(succLf, -d.lag()), predDur - 1);
            default -> subWorkDays(addWorkDays(succLs, -d.lag()), 1);
        };
    }

    private List<Long> topoSort(List<SchedTask> tasks, List<Dep> deps, Map<Long, SchedTask> byId) {
        Map<Long, Integer> indeg = new HashMap<>();
        Map<Long, List<Long>> adj = new HashMap<>();
        for (SchedTask t : tasks) {
            indeg.put(t.id(), 0);
        }
        Set<String> seen = new HashSet<>();
        for (Dep d : deps) {
            if (!byId.containsKey(d.pred()) || !byId.containsKey(d.succ())) {
                continue;
            }
            String edge = d.pred() + ">" + d.succ();
            if (!seen.add(edge)) {
                throw new ServiceException("存在重复依赖关系");
            }
            adj.computeIfAbsent(d.pred(), k -> new ArrayList<>()).add(d.succ());
            indeg.merge(d.succ(), 1, Integer::sum);
        }
        Deque<Long> queue = new ArrayDeque<>();
        indeg.forEach((id, deg) -> {
            if (deg == 0) {
                queue.add(id);
            }
        });
        List<Long> order = new ArrayList<>();
        while (!queue.isEmpty()) {
            Long id = queue.poll();
            order.add(id);
            for (Long next : adj.getOrDefault(id, List.of())) {
                if (indeg.merge(next, -1, Integer::sum) == 0) {
                    queue.add(next);
                }
            }
        }
        if (order.size() != tasks.size()) {
            throw new ServiceException("任务依赖存在循环：" + findCycle(tasks, deps, byId));
        }
        return order;
    }

    private String findCycle(List<SchedTask> tasks, List<Dep> deps, Map<Long, SchedTask> byId) {
        Map<Long, List<Long>> adj = new HashMap<>();
        for (Dep d : deps) {
            if (byId.containsKey(d.pred()) && byId.containsKey(d.succ())) {
                adj.computeIfAbsent(d.pred(), k -> new ArrayList<>()).add(d.succ());
            }
        }
        Set<Long> visited = new HashSet<>();
        for (SchedTask t : tasks) {
            List<Long> path = new ArrayList<>();
            Set<Long> onPath = new HashSet<>();
            String cycle = dfs(t.id(), adj, visited, onPath, path);
            if (cycle != null) {
                return cycle;
            }
        }
        return "未知环";
    }

    private String dfs(Long id, Map<Long, List<Long>> adj, Set<Long> visited, Set<Long> onPath, List<Long> path) {
        if (onPath.contains(id)) {
            int idx = path.indexOf(id);
            List<Long> cycle = new ArrayList<>(path.subList(idx, path.size()));
            cycle.add(id);
            return cycle.stream().map(String::valueOf).reduce((a, b) -> a + "→" + b).orElse("");
        }
        if (!visited.add(id)) {
            return null;
        }
        path.add(id);
        onPath.add(id);
        for (Long next : adj.getOrDefault(id, List.of())) {
            String r = dfs(next, adj, visited, onPath, path);
            if (r != null) {
                return r;
            }
        }
        path.remove(path.size() - 1);
        onPath.remove(id);
        return null;
    }

    public boolean isWorkDay(LocalDate d) {
        DayOfWeek dow = d.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(d);
    }

    public LocalDate addWorkDays(LocalDate from, int days) {
        LocalDate d = from;
        if (days >= 0) {
            int added = 0;
            while (added < days) {
                d = d.plusDays(1);
                if (isWorkDay(d)) {
                    added++;
                }
            }
            return d;
        }
        return subWorkDays(d, -days);
    }

    public LocalDate subWorkDays(LocalDate from, int days) {
        LocalDate d = from;
        int sub = 0;
        while (sub < days) {
            d = d.minusDays(1);
            if (isWorkDay(d)) {
                sub++;
            }
        }
        return d;
    }

    /** b−a 的工作日数（含 a 不含 b 的口径差 1 由调用方保证）；b<a 返回负 */
    public int workDaysBetween(LocalDate a, LocalDate b) {
        if (a.equals(b)) {
            return 0;
        }
        if (b.isBefore(a)) {
            return -workDaysBetween(b, a);
        }
        int n = 0;
        LocalDate d = a;
        while (d.isBefore(b)) {
            if (isWorkDay(d)) {
                n++;
            }
            d = d.plusDays(1);
        }
        return n;
    }
}