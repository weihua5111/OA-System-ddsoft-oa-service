package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 通用报表的一个图表系列。
 *
 * <p>20261030-chenweihua：分类轴标签与数值一一对应，
 * 数值必须是 JSON number（否则前端画出来的是一条 0 线）。
 */
@Data
@Schema(description = "通用报表图表系列")
public class CrmReportChartVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 系列名 */
    @Schema(description = "系列名")
    private String name;

    /** 分类轴标签 */
    @Schema(description = "分类轴标签")
    private List<String> labels = new ArrayList<>();

    /** 数值轴数据，与 labels 一一对应 */
    @Schema(description = "数值轴数据")
    @JsonSerialize(contentUsing = CrmNumberSerializer.class)
    private List<BigDecimal> values = new ArrayList<>();

    public CrmReportChartVO() {
    }

    public CrmReportChartVO(String name, List<String> labels, List<BigDecimal> values) {
        this.name = name;
        this.labels = labels;
        this.values = values;
    }
}
