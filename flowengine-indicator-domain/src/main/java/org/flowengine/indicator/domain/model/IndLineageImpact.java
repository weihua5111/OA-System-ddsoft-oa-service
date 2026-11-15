package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 变更影响面（契约 LineageImpact）：改口径/停用该指标会波及谁。
 * 消费端是固定目录（应用层常量），衍生指标来自关系表构成型目标。
 */
@Data
@Schema(description = "变更影响面")
public class IndLineageImpact {

    private List<Consumer> consumers;

    private List<Ref> indicators;

    /** 高/中/低 */
    private String risk;

    private String note;

    @Data
    @Schema(description = "消费端")
    public static class Consumer {

        private String id;

        private String name;

        private String kind;

        private String owner;
    }

    @Data
    @Schema(description = "受影响指标引用")
    public static class Ref {

        private String id;

        private String name;
    }
}