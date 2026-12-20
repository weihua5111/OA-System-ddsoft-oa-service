package org.flowengine.asset.domain.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事件流水。20261219-chenweihua：Append-only，仓储端口刻意不提供 update/delete。
 */
@Data
public class AssetEvent {

    private Long id;
    private Long assetId;
    private String assetNo;
    private String eventType;
    private String fromValue;
    private String toValue;
    private Long billId;
    private String billNo;
    private LocalDateTime eventTime;
    private Long deptId;
    private Long locationId;
    private Long operator;
    private String operatorName;
    private String remark;
    private String tenantId;
    private String delFlag = "0";
    private Long createBy;
    private LocalDateTime createTime;
}
