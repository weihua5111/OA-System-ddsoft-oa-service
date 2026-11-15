package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 血缘溯源轨迹（契约 OpsTraceRow）。chain 是三段灯色（源系统/数据中心/平台）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "血缘溯源轨迹")
public class IndOpsTraceRow {

    private String indicatorId;

    private String indicatorName;

    private String srcSystem;

    /** 实际取数来源（可能是过渡加工） */
    private String realSrc;

    /** 源表名（DB 列名 table_name） */
    private String table;

    /** 源字段名（DB 列名 field_name） */
    private String field;

    /** 取数方式 */
    private String way;

    private String freq;

    private String status;

    /** 三段灯色：src/dc/platform */
    private IndTraceChain chain;
}
