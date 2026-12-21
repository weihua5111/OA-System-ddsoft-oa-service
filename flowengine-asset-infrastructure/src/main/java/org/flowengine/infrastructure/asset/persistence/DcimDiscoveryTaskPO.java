package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_discovery_task")
public class DcimDiscoveryTaskPO extends AssetBasePO {
    private String taskNo;
    private String protocol;
    private String targetRange;
    private Integer interval;
    private String status;
    private LocalDateTime lastScan;
}
