package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_sla_record")
public class AssetItsSlaRecordPO extends AssetBasePO {

    private String bizType;
    private String bizId;
    private Long policyId;
    private LocalDateTime startTime;
    private LocalDateTime responseDue;
    private LocalDateTime resolveDue;
    private LocalDateTime respondedAt;
    private LocalDateTime resolvedAt;
    private Integer breachFlag;
    private Integer escalateLevel;
    private String status;
}
