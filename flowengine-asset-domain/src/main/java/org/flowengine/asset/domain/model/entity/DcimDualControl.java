package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** DCIM 双人复核；高危操作复核独立留痕，复核人与操作人分离，复用统一审计通道；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimDualControl extends AssetBaseEntity {
    private String operation;
    private String operator;
    private String reviewer;
    private String status;
    private String riskLevel;
    private String reviewRemark;
}
