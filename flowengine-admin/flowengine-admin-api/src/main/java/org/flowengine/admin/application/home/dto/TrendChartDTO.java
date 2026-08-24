package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 趋势图数据DTO
 * 用于柱状图展示
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "趋势图数据DTO")
public class TrendChartDTO {

    @Schema(description = "X轴数据")
    private List<String> xAxis;

    @Schema(description = "系列数据")
    private List<SeriesDTO> series;

    @Data
    @Schema(description = "系列数据项")
    public static class SeriesDTO {

        @Schema(description = "系列名称")
        private String name;

        @Schema(description = "数据值")
        private List<Integer> data;
    }
}
