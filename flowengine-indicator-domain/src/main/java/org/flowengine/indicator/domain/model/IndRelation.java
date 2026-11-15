package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 指标关系（契约 IndicatorRelation）：构成/关联/层级。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "指标关系")
public class IndRelation {

    private String id;

    private String type;

    private String targetId;

    private String targetName;

    /** 构成权重 %（关联型可空）。装箱 Double 会被全局 Number→String 口径变字符串，显式摘出 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double weight;

    private String note;
}