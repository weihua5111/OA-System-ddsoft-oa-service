package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** DCIM 访客预约；预约审批与进出状态分列，门禁未接入前状态标注待接入；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimVisitorBooking extends AssetBaseEntity {
    private String visitorNo;
    private String name;
    private String company;
    private LocalDateTime visitTime;
    private String escort;
    private String approvalStatus;
    private String accessStatus;
}
