package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_change_order")
public class DcimChangeOrderPO extends AssetBasePO {
    private String changeNo;
    private String type;
    private Long deviceId;
    private LocalDateTime planTime;
    private String status;
    private String bpmnInstanceId;
    private String approver;
    private String riskLevel;
}
