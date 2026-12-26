package org.flowengine.audit.application.dto.dashboard;

import lombok.Data;
import org.flowengine.audit.domain.model.stat.HeatmapCell;

import java.util.List;

/**
 * 风险 5×5 热力图。`type=inherent` 固有风险 / `residual` 剩余风险；缺格补 0，固定 25 格。
 */
@Data
public class DashboardHeatmapDto {

    /** inherent | residual */
    private String type;

    /** 矩阵阶数（固定 5） */
    private int scale;

    private List<HeatmapCell> cells;
}
