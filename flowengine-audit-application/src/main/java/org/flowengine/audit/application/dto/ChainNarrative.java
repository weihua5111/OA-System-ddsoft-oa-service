package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.entity.ProcessNarrative;
import org.flowengine.audit.domain.model.entity.Risk;

import java.util.List;

/** 流程叙述链条节点：叙述 + 映射到的风险 + 控制点。 */
public record ChainNarrative(ProcessNarrative narrative, List<Risk> risks, List<Control> controls) {
}
