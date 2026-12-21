package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** DCIM 变更单；上架/下架/割接变更单带 BPMN 流程实例 ID，审批复用既有流程引擎不重造；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimChangeOrder extends AssetBaseEntity {
    private String changeNo;
    private String type;
    private Long deviceId;
    private LocalDateTime planTime;
    private String status;
    private String bpmnInstanceId;
    private String approver;
    private String riskLevel;
}
