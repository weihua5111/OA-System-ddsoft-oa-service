package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_out_of_band_task")
public class DcimOobTaskPO extends AssetBasePO {
    private String taskNo;
    private Long deviceId;
    private String command;
    private String status;
    private String operator;
    private String gatewayStatus;
    private String execResult;
}
