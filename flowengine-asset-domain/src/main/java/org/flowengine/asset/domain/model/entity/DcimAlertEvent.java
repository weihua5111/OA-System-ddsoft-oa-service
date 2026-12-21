package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** DCIM 告警闭环；去重键抑制重复告警，确认/派单/关闭分步留字段，闭环状态每一步可追溯；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimAlertEvent extends AssetBaseEntity {
    private String alertNo;
    private Long pointId;
    private String level;
    private String message;
    private LocalDateTime triggerTime;
    private String status;
    private String assignee;
    private String dedupKey;
    private Boolean suppressed;
    private String confirmBy;
    private LocalDateTime confirmTime;
    private String closeRemark;
    private LocalDateTime closeTime;
}
