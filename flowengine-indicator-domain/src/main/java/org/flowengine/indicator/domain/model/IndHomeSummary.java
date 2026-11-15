package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 首页汇总（契约 HomeSummary）。rate = ingested/total*100（保留 2 位）；
 * demoCount 是演示样例个数，接口态取 0；deptStats/unitIngest 来自落表 JSON。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "首页汇总")
public class IndHomeSummary {

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer total;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer ingested;

    /** 出数率 % = ingested/total*100 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double rate;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer direct;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer manual;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer monitored;

    /** 演示样例个数，接口态恒为 0 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer demoCount;

    private List<IndDeptStat> deptStats;

    private List<IndUnitIngest> unitIngest;
}
