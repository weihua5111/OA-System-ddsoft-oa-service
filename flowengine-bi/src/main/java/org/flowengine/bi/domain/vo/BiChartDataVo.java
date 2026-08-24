package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 图表数据VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiChartDataVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 图表ID */
    private Long chartId;

    /** 图表类型 */
    private String chartType;

    /** X轴数据 */
    private String[] xAxisData;

    /** 系列数据 */
    private SeriesData[] seriesData;

    /** 图例数据 */
    private String[] legendData;

    /** 完整ECharts配置JSON */
    private String configJson;

    /** 图表数据 */
    @Data
    public static class SeriesData implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        /** 系列名称 */
        private String name;

        /** 系列类型 */
        private String type;

        /** 数据值 */
        private Object[] data;

        /** 样式配置 */
        private Object style;
    }
}
