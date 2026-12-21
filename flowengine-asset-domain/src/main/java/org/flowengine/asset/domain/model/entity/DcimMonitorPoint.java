package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** DCIM 动环监测点；阈值与数据来源标注同表；采集器接入前固定标注，避免演示值被当成实时采集值；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimMonitorPoint extends AssetBaseEntity {
    private String pointName;
    private String type;
    private Long deviceId;
    private String integrationSource;
    private String threshold;
    private String status;
    private String value;
    private Boolean isDemo;
}
