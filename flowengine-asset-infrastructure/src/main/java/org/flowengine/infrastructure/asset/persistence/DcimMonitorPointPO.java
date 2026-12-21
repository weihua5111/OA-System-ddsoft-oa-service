package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_monitor_point")
public class DcimMonitorPointPO extends AssetBasePO {
    private String pointName;
    private String type;
    private Long deviceId;
    private String integrationSource;
    private String threshold;
    private String status;
    private String value;
    private Boolean isDemo;
}
