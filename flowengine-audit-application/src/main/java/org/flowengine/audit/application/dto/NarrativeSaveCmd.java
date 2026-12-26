package org.flowengine.audit.application.dto;

import java.util.List;

/** 流程叙述批量保存入参（全量替换该流程下的叙述）。 */
public record NarrativeSaveCmd(List<NarrativeCmd> narratives) {
}
