package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_alert_event")
public class DcimAlertEventPO extends AssetBasePO {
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
