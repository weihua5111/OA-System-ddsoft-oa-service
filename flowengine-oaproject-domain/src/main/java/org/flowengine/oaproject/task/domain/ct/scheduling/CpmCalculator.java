package org.flowengine.oaproject.task.domain.ct.scheduling;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261116-chenweihua：CPM 关键路径计算器（ct 重构 T0-06，纯函数可单测）
 *
 * <p>根治旧系统「关键路径仅 Mock 生效」：服务端真实计算 ES/EF/LS/LF/
 * totalFloat/freeFloat/critical 并随甘特 VO 下发。支持 FS/SS/FF/SF + lag，
 * 时间单位为天。依赖图存在环路时 fail-fast（应用层已防环，此处兜底）。
 */
public final class CpmCalculator {

    /** 节点：工期天数（无排期任务按 1 天兜底，由调用方决定） */
    public record Node(long id, int durationDays) {
    }

    /** 边：前置 → 后继 */
    public record Edge(long predecessorId, long successorId, String type, int lagDays) {
    }

    public record Result(long taskId, int es, int ef, int ls, int lf,
                         int totalFloat, int freeFloat, boolean critical) {
    }

    private CpmCalculator() {
    }

    public static List<Result> compute(List<Node> nodes, List<Edge> edges) {
        Map<Long, Node> nodeIndex = new HashMap<>();
        for (Node n : nodes) {
            nodeIndex.put(n.id(), n);
        }
        Map<Long, List<Edge>> outgoing = new HashMap<>();
        Map<Long, List<Edge>> incoming = new HashMap<>();
        Map<Long, Integer> indegree = new HashMap<>();
        for (Node n : nodes) {
            indegree.put(n.id(), 0);
        }
        for (Edge e : edges) {
            if (!nodeIndex.containsKey(e.predecessorId()) || !nodeIndex.containsKey(e.successorId())) {
                continue;
            }
            outgoing.computeIfAbsent(e.predecessorId(), k -> new ArrayList<>()).add(e);
            incoming.computeIfAbsent(e.successorId(), k -> new ArrayList<>()).add(e);
            indegree.merge(e.successorId(), 1, Integer::sum);
        }
        List<Long> order = topoSort(nodeIndex.keySet(), indegree, outgoing);

        Map<Long, Integer> es = new HashMap<>();
        Map<Long, Integer> ef = new HashMap<>();
        for (long id : order) {
            int dur = Math.max(1, nodeIndex.get(id).durationDays());
            int start = 0;
            for (Edge e : incoming.getOrDefault(id, List.of())) {
                start = Math.max(start, forwardConstraint(e, es, ef, nodeIndex));
            }
            es.put(id, start);
            ef.put(id, start + dur);
        }
        int projectEnd = ef.values().stream().mapToInt(Integer::intValue).max().orElse(0);

        Map<Long, Integer> lf = new HashMap<>();
        Map<Long, Integer> ls = new HashMap<>();
        for (int i = order.size() - 1; i >= 0; i--) {
            long id = order.get(i);
            int dur = Math.max(1, nodeIndex.get(id).durationDays());
            int finish = projectEnd;
            for (Edge e : outgoing.getOrDefault(id, List.of())) {
                finish = Math.min(finish, backwardConstraint(e, ls, lf, nodeIndex));
            }
            lf.put(id, finish);
            ls.put(id, finish - dur);
        }

        List<Result> results = new ArrayList<>();
        for (Node n : nodes) {
            long id = n.id();
            int totalFloat = ls.get(id) - es.get(id);
            int freeFloat = projectEnd - ef.get(id);
            for (Edge e : outgoing.getOrDefault(id, List.of())) {
                freeFloat = Math.min(freeFloat, freeFloatConstraint(e, es, ef));
            }
            results.add(new Result(id, es.get(id), ef.get(id), ls.get(id), lf.get(id),
                    totalFloat, Math.max(0, freeFloat), totalFloat == 0));
        }
        return results;
    }

    private static int forwardConstraint(Edge e, Map<Long, Integer> es, Map<Long, Integer> ef,
                                         Map<Long, Node> nodes) {
        int lag = e.lagDays();
        int succDur = Math.max(1, nodes.get(e.successorId()).durationDays());
        return switch (e.type() == null ? "FS" : e.type()) {
            case "SS" -> es.get(e.predecessorId()) + lag;
            case "FF" -> ef.get(e.predecessorId()) + lag - succDur;
            case "SF" -> es.get(e.predecessorId()) + lag - succDur;
            default -> ef.get(e.predecessorId()) + lag;
        };
    }

    private static int backwardConstraint(Edge e, Map<Long, Integer> ls, Map<Long, Integer> lf,
                                          Map<Long, Node> nodes) {
        int lag = e.lagDays();
        int predDur = Math.max(1, nodes.get(e.predecessorId()).durationDays());
        return switch (e.type() == null ? "FS" : e.type()) {
            case "SS" -> ls.get(e.successorId()) - lag + predDur;
            case "FF" -> lf.get(e.successorId()) - lag;
            case "SF" -> lf.get(e.successorId()) - lag + predDur;
            default -> ls.get(e.successorId()) - lag;
        };
    }

    private static int freeFloatConstraint(Edge e, Map<Long, Integer> es, Map<Long, Integer> ef) {
        int lag = e.lagDays();
        return switch (e.type() == null ? "FS" : e.type()) {
            case "SS" -> es.get(e.successorId()) - es.get(e.predecessorId()) - lag;
            case "FF", "SF" -> ef.get(e.successorId()) - ef.get(e.predecessorId()) - lag;
            default -> es.get(e.successorId()) - ef.get(e.predecessorId()) - lag;
        };
    }

    private static List<Long> topoSort(Set<Long> ids, Map<Long, Integer> indegree,
                                       Map<Long, List<Edge>> outgoing) {
        Deque<Long> queue = new ArrayDeque<>();
        Map<Long, Integer> deg = new HashMap<>(indegree);
        for (long id : ids) {
            if (deg.get(id) == 0) {
                queue.add(id);
            }
        }
        List<Long> order = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        while (!queue.isEmpty()) {
            long cur = queue.poll();
            order.add(cur);
            visited.add(cur);
            for (Edge e : outgoing.getOrDefault(cur, List.of())) {
                int d = deg.merge(e.successorId(), -1, Integer::sum);
                if (d == 0) {
                    queue.add(e.successorId());
                }
            }
        }
        if (order.size() != ids.size()) {
            throw new IllegalArgumentException("依赖图存在环路，无法计算关键路径");
        }
        return order;
    }
}