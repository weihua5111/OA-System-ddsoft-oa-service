package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_discovery_diff")
public class DcimDiscoveryDiffPO extends AssetBasePO {
    private Long taskId;
    private Long deviceId;
    private String diffType;
    private String detail;
    private Boolean confirmed;
}
