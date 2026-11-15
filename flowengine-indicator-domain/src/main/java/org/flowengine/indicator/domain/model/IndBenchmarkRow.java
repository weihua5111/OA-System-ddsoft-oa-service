package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 对标数据（契约 BenchmarkRow）。vsTarget/vsHistory/vsRisk 是三组嵌套对比对象，
 * 数值均由 derive 现算；用 primitive double 承载，避开全局 Number→String 口径。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "对标数据")
public class IndBenchmarkRow {

    private String indicatorId;

    private String indicatorName;

    private String unit;

    /** 对目标：当前累计 vs 目标 */
    private VsTarget vsTarget;

    /** 对历史：当前累计 vs 去年同期 */
    private VsHistory vsHistory;

    /** 对风险：当前累计 vs 风险线（目标×0.9） */
    private VsRisk vsRisk;

    @Data
    @Schema(description = "对标-对目标")
    public static class VsTarget {

        private double value;

        private double target;

        /** 偏差百分比（目标为 0 时兜底 0） */
        private double dev;
    }

    @Data
    @Schema(description = "对标-对历史")
    public static class VsHistory {

        private double value;

        private double last;

        private double yoy;
    }

    @Data
    @Schema(description = "对标-对风险")
    public static class VsRisk {

        private double value;

        private double risk;

        /** 安全裕度百分比（风险线为 0 时兜底 0） */
        private double margin;
    }
}