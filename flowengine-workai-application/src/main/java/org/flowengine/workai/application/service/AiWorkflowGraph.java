package org.flowengine.workai.application.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 工作流图结构视图：统一读取顶层 edges（兼容旧版 config.next/trueNext/falseNext），提供分支选择与并行汇合点计算。
 * 20261228-chenweihua
 */
final class AiWorkflowGraph {

    record Edge(String id, String source, String target, String condition, boolean isDefault) {
    }

    private static final int MAX_ADJACENT = 8;

    private final Map<String, JsonNode> nodes;
    private final Map<String, List<Edge>> outgoing;

    private AiWorkflowGraph(Map<String, JsonNode> nodes, Map<String, List<Edge>> outgoing) {
        this.nodes = nodes;
        this.outgoing = outgoing;
    }

    static AiWorkflowGraph parse(JsonNode root) {
        Map<String, JsonNode> nodes = new LinkedHashMap<>();
        for (JsonNode n : root.path("nodes")) {
            String id = n.path("id").asText("");
            if (!id.isBlank()) {
                nodes.put(id, n);
            }
        }
        Map<String, List<Edge>> outgoing = new LinkedHashMap<>();
        nodes.keySet().forEach(id -> outgoing.put(id, new ArrayList<>()));
        JsonNode edgesNode = root.path("edges");
        boolean authoritative = edgesNode.isArray() && !edgesNode.isEmpty();
        if (authoritative) {
            int seq = 1;
            for (JsonNode e : edgesNode) {
                String source = e.path("source").asText("");
                String target = e.path("target").asText("");
                if (source.isBlank() || target.isBlank() || !nodes.containsKey(source)) {
                    continue;
                }
                String id = e.path("id").asText("e_" + seq);
                outgoing.get(source).add(new Edge(id, source, target, e.path("condition").asText(""),
                        e.path("isDefault").asBoolean(false)));
                seq++;
            }
        } else {
            buildLegacyEdges(nodes, outgoing);
        }
        return new AiWorkflowGraph(nodes, outgoing);
    }

    private static void buildLegacyEdges(Map<String, JsonNode> nodes, Map<String, List<Edge>> outgoing) {
        int seq = 1;
        for (Map.Entry<String, JsonNode> entry : nodes.entrySet()) {
            String source = entry.getKey();
            JsonNode node = entry.getValue();
            String type = node.path("type").asText("").toUpperCase();
            JsonNode config = node.path("config");
            if ("CONDITION".equals(type)) {
                JsonNode branches = config.path("branches");
                if (branches.isArray() && !branches.isEmpty()) {
                    int i = 1;
                    for (JsonNode b : branches) {
                        String target = b.path("target").asText("");
                        if (!target.isBlank()) {
                            outgoing.get(source).add(new Edge(b.path("id").asText("br_" + i), source, target,
                                    b.path("condition").asText(""), b.path("isDefault").asBoolean(false)));
                        }
                        i++;
                    }
                } else {
                    String expr = config.path("expr").asText("");
                    String trueNext = config.path("trueNext").asText("");
                    String falseNext = config.path("falseNext").asText("");
                    if (!trueNext.isBlank()) {
                        outgoing.get(source).add(new Edge("e_" + seq++, source, trueNext, expr, false));
                    }
                    if (!falseNext.isBlank()) {
                        outgoing.get(source).add(new Edge("e_" + seq++, source, falseNext, "", true));
                    }
                }
            } else if (!"END".equals(type)) {
                JsonNode nexts = config.path("nexts");
                if (nexts.isArray() && !nexts.isEmpty()) {
                    for (JsonNode t : nexts) {
                        String target = t.asText("");
                        if (!target.isBlank()) {
                            outgoing.get(source).add(new Edge("e_" + seq++, source, target, "", false));
                        }
                    }
                } else {
                    String next = config.path("next").asText("");
                    if (!next.isBlank()) {
                        outgoing.get(source).add(new Edge("e_" + seq++, source, next, "", false));
                    }
                }
            }
        }
    }

    JsonNode node(String id) {
        return nodes.get(id);
    }

    Map<String, JsonNode> nodes() {
        return nodes;
    }

    List<Edge> out(String nodeId) {
        return outgoing.getOrDefault(nodeId, List.of());
    }

    Map<String, List<Edge>> outgoing() {
        return outgoing;
    }

    /** 条件路由：按顺序选择首条条件命中的出边，否则使用默认边（兼容未标默认时取无条件的最后一条）。 */
    Edge chooseBranch(String nodeId, java.util.function.Predicate<String> evaluator) {
        List<Edge> edges = out(nodeId);
        Edge fallback = null;
        for (Edge edge : edges) {
            if (edge.isDefault() || edge.condition() == null || edge.condition().isBlank()) {
                if (fallback == null) {
                    fallback = edge;
                }
                continue;
            }
            if (evaluator.test(edge.condition())) {
                return edge;
            }
        }
        return fallback;
    }

    /**
     * 静态找出多个并行分支最早共同可达的汇合节点；若不存在公共下游则返回 null。
     * 优先选择距离各分支起点最大距离最小的节点，避免把深层节点误当汇合点。
     */
    String findJoin(List<String> targets) {
        if (targets.size() < 2) {
            return null;
        }
        List<Map<String, Integer>> dists = new ArrayList<>();
        for (String target : targets) {
            dists.add(distances(target));
        }
        Set<String> common = new LinkedHashSet<>(dists.get(0).keySet());
        for (int i = 1; i < dists.size(); i++) {
            common.retainAll(dists.get(i).keySet());
        }
        if (common.isEmpty()) {
            return null;
        }
        List<String> candidates = new ArrayList<>(common);
        candidates.sort(Comparator
                .comparingInt((String id) -> dists.stream().mapToInt(m -> m.get(id)).max().orElse(0))
                .thenComparingInt(id -> dists.stream().mapToInt(m -> m.get(id)).sum())
                .thenComparingInt(id -> dists.get(0).get(id)));
        return candidates.get(0);
    }

    private Map<String, Integer> distances(String start) {
        Map<String, Integer> dist = new LinkedHashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        dist.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            int d = dist.get(current);
            for (Edge edge : out(current)) {
                if (!dist.containsKey(edge.target())) {
                    dist.put(edge.target(), d + 1);
                    queue.add(edge.target());
                }
            }
        }
        return dist;
    }

    static int maxAdjacent() {
        return MAX_ADJACENT;
    }
}