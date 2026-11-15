package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 溯源链路灯色（契约 OpsTraceRow.chain）。三段各自 green/yellow/red/gray。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "溯源链路灯色")
public class IndTraceChain {

    /** 源系统段 */
    private String src;

    /** 数据中心段 */
    private String dc;

    /** 平台段 */
    private String platform;
}
