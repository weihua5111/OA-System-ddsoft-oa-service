package org.flowengine.audit.domain.model.stat;

import lombok.Data;

/**
 * 5×5 风险热力图单元格：剩余风险「可能性 × 影响」落入的数量。
 */
@Data
public class HeatmapCell {

    private Integer likelihood;

    private Integer impact;

    private Long cnt;

    public long count() {
        return cnt == null ? 0L : cnt;
    }
}