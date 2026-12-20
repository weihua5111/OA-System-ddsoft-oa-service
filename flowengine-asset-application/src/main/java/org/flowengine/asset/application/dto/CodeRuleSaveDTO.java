package org.flowengine.asset.application.dto;

import java.util.List;

public record CodeRuleSaveDTO(String id, List<CodeSegmentDTO> segments, Integer revision) {
}
