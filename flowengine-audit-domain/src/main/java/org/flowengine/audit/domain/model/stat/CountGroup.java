package org.flowengine.audit.domain.model.stat;

import lombok.Data;

/**
 * 分组计数结果（维度 → 数量），用于看板分布统计。
 */
@Data
public class CountGroup {

    private String keyValue;

    private Long cnt;

    public long count() {
        return cnt == null ? 0L : cnt;
    }
}