package org.flowengine.asset.application.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AssetEventVO {
    private String id;
    private String assetId;
    private String eventType;
    private String fromValue;
    private String toValue;
    private String billId;
    private LocalDateTime eventTime;
    private String deptId;
    private String locationId;
    private String operator;
    private String remark;
}
