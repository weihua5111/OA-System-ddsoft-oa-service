package org.flowengine.oaproject.task.domain.ct.statemachine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261116-chenweihua：状态方案领域模型（ct 重构 T0-04）
 *
 * <p>承载 ct_status + ct_transition 的配置快照。配置合法性在加载/保存时校验：
 * 终态（DONE/CANCELLED 类别）除显式重开转换外不得流出；不得存在孤岛状态。
 * 项目/类型覆盖方案与全局默认方案的优先级选择在应用层完成，本类只负责单一方案。
 */
public class StatusScheme {

    public record StatusDef(String code, String name, String category, String color, int sortOrder) {
    }

    public record TransitionDef(String fromCode, String toCode, String guardJson) {
    }

    private final Long schemeId;
    private final Map<String, StatusDef> statuses = new HashMap<>();
    private final List<TransitionDef> transitions = new ArrayList<>();

    public StatusScheme(Long schemeId) {
        this.schemeId = schemeId;
    }

    public Long getSchemeId() {
        return schemeId;
    }

    public void addStatus(StatusDef def) {
        statuses.put(def.code(), def);
    }

    public void addTransition(TransitionDef def) {
        transitions.add(def);
    }

    public StatusDef status(String code) {
        return statuses.get(code);
    }

    public Map<String, StatusDef> allStatuses() {
        return Map.copyOf(statuses);
    }

    public List<TransitionDef> allTransitions() {
        return List.copyOf(transitions);
    }

    public boolean isDoneCategory(String code) {
        StatusDef d = statuses.get(code);
        return d != null && "DONE".equals(d.category());
    }

    public boolean isTerminal(String code) {
        StatusDef d = statuses.get(code);
        return d != null && ("DONE".equals(d.category()) || "CANCELLED".equals(d.category()));
    }

    /**
     * 查找转换定义；不存在即非法流转（默认拒绝，fail-closed）。
     */
    public TransitionDef findTransition(String fromCode, String toCode) {
        for (TransitionDef t : transitions) {
            if (t.fromCode().equals(fromCode) && t.toCode().equals(toCode)) {
                return t;
            }
        }
        return null;
    }

    /**
     * 配置合法性校验（保存配置时调用，返回全部违规项）。
     */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        for (TransitionDef t : transitions) {
            if (!statuses.containsKey(t.fromCode())) {
                errors.add("转换源状态未定义: " + t.fromCode());
            }
            if (!statuses.containsKey(t.toCode())) {
                errors.add("转换目标状态未定义: " + t.toCode());
            }
            if (isTerminal(t.fromCode()) && !isReopen(t)) {
                errors.add("终态 " + t.fromCode() + " 不允许流出（重开需显式配置到 DOING 类别）: -> " + t.toCode());
            }
        }
        // 孤岛检测：除初始态外，每个状态必须可达（存在入边）
        Set<String> hasIncoming = new HashSet<>();
        for (TransitionDef t : transitions) {
            hasIncoming.add(t.toCode());
        }
        for (String code : statuses.keySet()) {
            StatusDef d = statuses.get(code);
            boolean initial = "TODO".equals(d.category()) && d.sortOrder() == 1;
            if (!initial && !hasIncoming.contains(code)) {
                errors.add("孤岛状态（无任何入边）: " + code);
            }
        }
        return errors;
    }

    private boolean isReopen(TransitionDef t) {
        StatusDef to = statuses.get(t.toCode());
        return "DONE".equals(statuses.get(t.fromCode()).category())
                && to != null && "DOING".equals(to.category());
    }
}