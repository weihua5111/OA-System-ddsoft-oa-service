package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 告警结果（契约 AlertResult）。数值字段都是 primitive，天然是 JSON number，不受全局 Number→String 影响。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "告警结果")
public class IndAlertResult {

    private String id;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String cycle;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double value;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double target;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double dev;

    /** 灯色：good/normal/watch/warn/none */
    private String level;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer streak;

    private String ruleId;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer precision;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer dir;

    /** 分组键：同组的结果合并推送 */
    private String groupId;

    private Boolean silenced;

    private Boolean inhibited;

    /** 首次出现时间 */
    private String firstSeen;

    /** 处置指引 */
    private String runbook;
}
