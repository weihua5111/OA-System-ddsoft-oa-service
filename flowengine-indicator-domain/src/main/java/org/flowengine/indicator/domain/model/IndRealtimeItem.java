package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 实时值（契约 RealtimeItem）。curve 是 24 点序列，List&lt;Double&gt; 元素须显式序列化为 JSON number。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "实时值")
public class IndRealtimeItem {

    private String id;

    private String name;

    private String unit;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double value;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double yoy;

    /** 24 点序列。装箱元素会被全局 Number→String 波及，须显式摘成 number */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> curve;
}
