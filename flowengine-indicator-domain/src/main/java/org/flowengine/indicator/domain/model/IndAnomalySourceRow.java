package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 异常检测来源行（ind_series_value 的一行：指标×组织×年×月）。
 * 保留物理主键 id 与 tenant_id，便于前端和审计直接回溯到来源行。
 */
@Data
@Schema(description = "异常检测来源行（ind_series_value）")
public class IndAnomalySourceRow {

    private Long id;

    private String indicatorId;

    private String orgId;

    private int statYear;

    private int monthNo;

    /** 本年当期值，未出数为 null */
    private Double tyValue;

    private Double lyValue;

    private Double planValue;

    private String tenantId;
}
