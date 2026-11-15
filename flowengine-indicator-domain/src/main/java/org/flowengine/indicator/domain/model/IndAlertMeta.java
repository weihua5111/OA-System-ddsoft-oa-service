package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 元监控（契约 alertMeta）。口径见任务书 §5.6：
 * 评估单元 = 指标×月；只在有标签期上评估；precision = hit/detected*100；
 * recall = hit/labeled*100；coverage = labeled/全部监测期数*100；missed = labeled-hit。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "告警元监控")
public class IndAlertMeta {

    /** 准确率 % */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double precision;

    /** 召回率 % */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double recall;

    /** 误报率 % = 100 - precision */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double falseRate;

    /** 标签覆盖率 % = labeled / 全部监测期数 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double coverage;

    /** 漏报数 = labeled - hit */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer missed;

    /** 检出数 = 落在有标签期上的告警数 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer detected;
}
