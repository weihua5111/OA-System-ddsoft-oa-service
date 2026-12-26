package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.OrgProcess;

import java.util.List;

/** 流程→风险→控制 联动视图。 */
public record ChainView(OrgProcess process, List<ChainNarrative> narratives) {
}
