package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.model.entity.AssetItsCiRelation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ITSM 领域规则。为什么放领域层：SLA 截止/升级与 CMDB 正向遍历都是纯计算，
 * 不依赖框架与仓储，便于独立测试防环与边界。
 */
public final class ItsmPolicy {

    private ItsmPolicy() {
    }

    // ---------- SLA 计时 ----------
    public static final String RELATION_DEPEND_ON = "DEPEND_ON";
    private static final int MAX_DEPTH = 8;

    /** SLA 计时结果：响应/解决截止、是否超时、升级级别。 */
    public record SlaClock(LocalDateTime responseDue, LocalDateTime resolveDue, int breachFlag, int escalateLevel) {
    }

    /** 截止=开始+时限；超时置 breach=1，临近升级阈值但未超时置 escalate=1。 */
    public static SlaClock clock(LocalDateTime start, int responseMin, int resolveMin,
                                 int escalateMin, LocalDateTime respondedAt, LocalDateTime resolvedAt,
                                 LocalDateTime now) {
        LocalDateTime responseDue = start.plusMinutes(responseMin);
        LocalDateTime resolveDue = start.plusMinutes(resolveMin);
        long minutesLeft = Duration.between(now, resolveDue).toMinutes();
        boolean breached = (respondedAt == null && now.isAfter(responseDue))
                || (resolvedAt == null && now.isAfter(resolveDue));
        int escalate = 0;
        if (!breached && minutesLeft >= 0 && minutesLeft <= escalateMin
                && (respondedAt == null || resolvedAt == null)) {
            escalate = 1;
        }
        return new SlaClock(responseDue, resolveDue, breached ? 1 : 0, escalate);
    }

    // ---------- CMDB 影响分析 ----------
    /** 层级影响结果：按层级分组的资产 ID。 */
    public record Impact(Map<Integer, List<Long>> levels, List<PathNode> nodes) {
    }

    /** 影响路径节点：资产 ID、层级、指向它的关系类型。 */
    public record PathNode(Long assetId, int level, String relationType) {
    }

    /**
     * 正向遍历 DEPEND_ON 边：从 root 出发，逐层返回直接/间接依赖资产。
     * visited 集合防环，MAX_DEPTH 限制深度，避免异常数据导致无限扩散。
     */
    public static Impact impact(Long root, List<AssetItsCiRelation> relations) {
        Map<Long, List<AssetItsCiRelation>> edges = new LinkedHashMap<>();
        for (AssetItsCiRelation r : relations) {
            if (!RELATION_DEPEND_ON.equals(r.getRelationType())) {
                continue;
            }
            edges.computeIfAbsent(r.getFromAssetId(), k -> new ArrayList<>()).add(r);
        }
        Set<Long> visited = new HashSet<>();
        visited.add(root);
        Deque<PathNode> queue = new ArrayDeque<>();
        queue.add(new PathNode(root, 0, null));
        List<PathNode> nodes = new ArrayList<>();
        while (!queue.isEmpty()) {
            PathNode current = queue.poll();
            if (current.level() >= MAX_DEPTH) {
                continue;
            }
            for (AssetItsCiRelation r : edges.getOrDefault(current.assetId(), List.of())) {
                if (visited.add(r.getToAssetId())) {
                    PathNode next = new PathNode(r.getToAssetId(), current.level() + 1, r.getRelationType());
                    nodes.add(next);
                    queue.add(next);
                }
            }
        }
        Map<Integer, List<Long>> grouped = new LinkedHashMap<>();
        for (PathNode node : nodes) {
            grouped.computeIfAbsent(node.level(), k -> new ArrayList<>()).add(node.assetId());
        }
        return new Impact(grouped, nodes);
    }
}
