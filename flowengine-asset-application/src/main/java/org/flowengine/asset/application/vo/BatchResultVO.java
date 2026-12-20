package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class BatchResultVO {
    private int successCount;
    private int failedCount;
    private List<Map<String, String>> failedItems;
}
