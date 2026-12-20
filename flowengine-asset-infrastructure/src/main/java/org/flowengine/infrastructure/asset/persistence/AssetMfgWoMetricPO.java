package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_wo_metric")
public class AssetMfgWoMetricPO extends AssetBasePO {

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
