package org.flowengine.crm.domain.report;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 通用报表的一个图表系列。
 *
 * <p>20261030-chenweihua：分类轴标签与数值一一对应，长度不一致时前端按短的一边截断。
 */
@Data
public class CrmReportChart {

    /** 系列名 */
    private String name;

    /** 分类轴标签 */
    private List<String> labels;

    /** 数值轴数据，与 labels 一一对应 */
    private List<BigDecimal> values;

    public CrmReportChart() {
    }

    public CrmReportChart(String name, List<String> labels, List<BigDecimal> values) {
        this.name = name;
        this.labels = labels;
        this.values = values;
    }
}
