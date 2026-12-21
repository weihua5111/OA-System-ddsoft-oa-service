package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_dual_control")
public class DcimDualControlPO extends AssetBasePO {
    private String operation;
    private String operator;
    private String reviewer;
    private String status;
    private String riskLevel;
    private String reviewRemark;
}
