package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberMapSerializer;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 预警规则（契约 AlertRule）。thresholds 是「等级→阈值」四档映射（契约 Record<'good'|'normal'|'watch'|'warn',number>），
 * 全局 Jackson 会把 Map 里的数值序列化成字符串，响应装配时须显式摘成 number。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "预警规则")
public class IndAlertRule {

    private String id;

    private String indicatorId;

    private String indicatorName;

    private String caliber;

    private String scene;

    private String level;

    private String cycle;

    private String effective;

    private String valid;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer templateId;

    private String templateName;

    private Boolean enabled;

    private String monitorItem;

    /** 四档阈值：good/normal/watch/warn → 阈值数值。整 Map 自定义序列化，保证值是 JSON number */
    @JsonSerialize(using = IndNumberMapSerializer.class)
    private Map<String, Double> thresholds;

    /** 预警等级个数，业务限制 2~4 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer levels;

    /** 告警分组：同指标+单位+周期聚合成一条 */
    private Boolean grouping;

    /** 静默策略命中的静默窗口 id */
    private String silence;

    /** 抑制策略命中的抑制规则 id */
    private String inhibit;

    /** 等待期：条件需持续 N 个周期才触发 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer pending;

    /** 升级策略 id */
    private String escalation;
}
