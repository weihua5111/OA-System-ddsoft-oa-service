package org.flowengine.oaproject.task.domain.ct.statemachine;

import java.util.List;

/**
 * 20261116-chenweihua：状态机（ct 重构 T0-04）
 *
 * <p>唯一流转判定入口：转换必须显式存在于方案中（默认拒绝），再经守卫评估。
 * 应用层 TaskStateAppService 是唯一调用方；结项/验收/重开全部走此路径，
 * 旧系统「结项直写 COMPLETED」旁路在此模型下不可能发生。
 */
public class StateMachine {

    public record Decision(boolean allowed, List<String> violations) {
        public static Decision ok() {
            return new Decision(true, List.of());
        }

        public static Decision deny(List<String> reasons) {
            return new Decision(false, List.copyOf(reasons));
        }
    }

    private final StatusScheme scheme;

    public StateMachine(StatusScheme scheme) {
        this.scheme = scheme;
    }

    public StatusScheme getScheme() {
        return scheme;
    }

    public Decision canTransit(String fromCode, String toCode, GuardContext ctx) {
        if (fromCode == null || toCode == null) {
            return Decision.deny(List.of("源/目标状态不能为空"));
        }
        if (fromCode.equals(toCode)) {
            return Decision.deny(List.of("目标状态与当前状态相同"));
        }
        if (scheme.status(fromCode) == null) {
            return Decision.deny(List.of("当前状态未在方案中定义: " + fromCode));
        }
        if (scheme.status(toCode) == null) {
            return Decision.deny(List.of("目标状态未在方案中定义: " + toCode));
        }
        StatusScheme.TransitionDef def = scheme.findTransition(fromCode, toCode);
        if (def == null) {
            return Decision.deny(List.of("不允许的流转: " + fromCode + " -> " + toCode));
        }
        List<String> violations = TransitionGuard.evaluate(def.guardJson(), ctx);
        return violations.isEmpty() ? Decision.ok() : Decision.deny(violations);
    }
}