package org.flowengine.asset.application.dto;

import java.util.List;

public record AssetBatchUpdateDTO(List<String> ids, AssetInfoEditDTO patch) {
}
