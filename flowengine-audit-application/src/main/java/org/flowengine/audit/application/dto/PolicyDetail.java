package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyDoc;

import java.util.List;

/** 制度详情：主档 + 关联流程。 */
public record PolicyDetail(PolicyDoc policy, List<OrgProcess> processes) {
}
