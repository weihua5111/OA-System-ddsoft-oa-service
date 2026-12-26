package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.SodConflict;
import org.flowengine.audit.domain.model.entity.SodRule;

/** 冲突详情：冲突记录 + 命中规则。 */
public record ConflictDetail(SodConflict conflict, SodRule rule) {
}
