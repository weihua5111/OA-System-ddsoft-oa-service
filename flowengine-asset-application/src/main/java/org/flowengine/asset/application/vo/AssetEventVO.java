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
    // 20261220-chenweihua：实体已有操作人姓名，出参补上，避免时间轴只能显示用户 ID
    private String operatorName;
    private String remark;
}
