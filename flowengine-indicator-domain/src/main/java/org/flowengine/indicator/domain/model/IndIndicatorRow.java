package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 20261115-chenweihua
 * 列表项与详情统一附带派生值与月度序列（契约 IndicatorRow = Indicator & {derive, month}），
 * 前端不再回查字典。derive/month 由应用层批量取序列后计算，禁止逐条 N+1。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "指标行（含派生值与月度序列）")
public class IndIndicatorRow extends IndIndicator {

    private IndDerive derive;

    private IndMonthSeries month;
}