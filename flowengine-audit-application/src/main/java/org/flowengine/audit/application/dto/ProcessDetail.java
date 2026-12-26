package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.entity.ProcessNarrative;

import java.util.List;

/** 流程详情：主档 + 叙述 + 关联制度。 */
public record ProcessDetail(OrgProcess process, List<ProcessNarrative> narratives, List<PolicyDoc> policies) {
}
