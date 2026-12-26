package org.flowengine.audit.domain.model.stat;

/**
 * 待转化缺陷候选（聚合自控制测试 audit_control_test 与 CSA 明细 audit_csa_item，两表由 BE-B 维护）。
 * 跨模块只读；上游表尚不存在时由基础设施层容错返回空列表。
 */
public record DeficiencyCandidate(
        String source,
        String sourceRefId,
        String sourceRefType,
        String title,
        String controlId,
        String controlName,
        String riskName,
        Integer score,
        String deficiencyId) {
}
