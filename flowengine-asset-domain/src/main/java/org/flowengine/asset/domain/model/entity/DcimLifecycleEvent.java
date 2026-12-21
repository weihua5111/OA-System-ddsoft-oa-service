package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** DCIM 生命周期状态留痕；Append-only 流水不设 revision：状态每次变更只追加，禁止改写历史；Append-only 领域对象，无框架注解。 */
@Data
public class DcimLifecycleEvent {

    private Long id;
    private String tenantId;
    private String delFlag = "0";
    private Long createBy;
    private java.time.LocalDateTime createTime;
    private Long updateBy;
    private java.time.LocalDateTime updateTime;
    private Long deviceId;
    private String fromStatus;
    private String toStatus;
    private String operator;
    private String reason;
    private LocalDateTime eventTime;
}
