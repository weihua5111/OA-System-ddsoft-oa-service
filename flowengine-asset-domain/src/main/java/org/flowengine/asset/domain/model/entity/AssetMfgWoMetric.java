package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** 工单工时指标；可靠性汇总的原始数据，Append-only 语义；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetMfgWoMetric extends AssetBaseEntity {

    private String woId;
    private Long assetId;
    private Integer responseMin;
    private Integer repairMin;
    private Integer downtimeMin;
    private Integer hangMin;
    private Integer partsChanged;
    private LocalDateTime startTime;
    private LocalDateTime finishTime;
}
