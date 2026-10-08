package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * BI 面板出参。
 * 20261007-chenweihua：P0 冻结——与前端 {@code Api.Reservation.BiPanel} 逐字段对应
 * （kpis/trend/rank/alerts 四段），前端大屏按此渲染，勿改结构。
 */
@Data
@Schema(description = "BI 面板数据")
public class BiPanelVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "面板 ID")
    private String panelId;

    @Schema(description = "面板名称")
    private String title;

    @Schema(description = "KPI 指标卡")
    private List<Kpi> kpis;

    @Schema(description = "趋势（近 14 天预约量）")
    private List<TrendPoint> trend;

    @Schema(description = "服务排行")
    private List<RankItem> rank;

    @Schema(description = "预警（SLA 超时 / 库存不足等）")
    private List<Alert> alerts;

    @Data
    @Schema(description = "KPI 指标卡")
    public static class Kpi implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String key;
        private String label;
        private Object value;
        private String unit;
        private Double trend;
    }

    @Data
    @Schema(description = "趋势点")
    public static class TrendPoint implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String date;
        private Long value;
    }

    @Data
    @Schema(description = "排行项")
    public static class RankItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String name;
        private Long value;
    }

    @Data
    @Schema(description = "预警项")
    public static class Alert implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** warn / error */
        private String level;
        private String text;
        private String time;
    }
}
