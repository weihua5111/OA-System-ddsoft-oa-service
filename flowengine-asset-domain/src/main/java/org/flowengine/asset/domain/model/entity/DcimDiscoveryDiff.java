package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** DCIM 发现差异确认；发现结果与台账比对存差异，人工确认后才落库，避免自动写入污染资产数据；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimDiscoveryDiff extends AssetBaseEntity {
    private Long taskId;
    private Long deviceId;
    private String diffType;
    private String detail;
    private Boolean confirmed;
}
