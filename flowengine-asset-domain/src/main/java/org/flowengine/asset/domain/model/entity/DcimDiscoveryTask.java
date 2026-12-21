package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** DCIM 自动发现任务；采集任务只存配置与凭据引用，执行状态标注待接入采集器，不伪造扫描结果；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimDiscoveryTask extends AssetBaseEntity {
    private String taskNo;
    private String protocol;
    private String targetRange;
    private Integer interval;
    private String status;
    private LocalDateTime lastScan;
}
