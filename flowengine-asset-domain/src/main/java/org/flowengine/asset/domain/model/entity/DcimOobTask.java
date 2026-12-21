package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** DCIM 带外命令台账；台账只登记操作意图与审计，网关接入前状态标注待接入，不伪装执行成功；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimOobTask extends AssetBaseEntity {
    private String taskNo;
    private Long deviceId;
    private String command;
    private String status;
    private String operator;
    private String gatewayStatus;
    private String execResult;
}
