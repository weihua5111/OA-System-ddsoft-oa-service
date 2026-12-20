package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** SLA 计时；截止=开始+时限，超时置 breach_flag 并升级；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetItsSlaRecord extends AssetBaseEntity {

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
