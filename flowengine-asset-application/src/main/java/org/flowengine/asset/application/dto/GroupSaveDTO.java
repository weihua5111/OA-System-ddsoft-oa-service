package org.flowengine.asset.application.dto;

import java.util.List;

public record GroupSaveDTO(String id, String groupName, String groupType, List<String> assetIds,
                           String remark, Integer revision, Boolean dissolved) {
}
