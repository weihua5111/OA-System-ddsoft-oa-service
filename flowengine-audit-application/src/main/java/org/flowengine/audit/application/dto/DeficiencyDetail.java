package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.DeficiencyAction;

import java.util.List;

/** 缺陷详情：主档 + 整改措施。 */
public record DeficiencyDetail(Deficiency deficiency, List<DeficiencyAction> actions) {
}
