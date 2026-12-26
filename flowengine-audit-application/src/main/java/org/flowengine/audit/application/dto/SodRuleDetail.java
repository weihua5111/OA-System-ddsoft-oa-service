package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.SodRolePair;
import org.flowengine.audit.domain.model.entity.SodRule;

import java.util.List;

/** SoD 规则详情：规则 + 互斥对。 */
public record SodRuleDetail(SodRule rule, List<SodRolePair> pairs) {
}
