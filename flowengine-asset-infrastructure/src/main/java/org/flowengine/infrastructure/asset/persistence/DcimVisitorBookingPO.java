package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_visitor_booking")
public class DcimVisitorBookingPO extends AssetBasePO {
    private String visitorNo;
    private String name;
    private String company;
    private LocalDateTime visitTime;
    private String escort;
    private String approvalStatus;
    private String accessStatus;
}
