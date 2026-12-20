package org.flowengine.asset.application.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LabelVO {
    private String id;
    private String assetId;
    private String labelNo;
    private String labelType;
    private String qrPayload;
    private String isPrimary;
    private String status;
    private String reason;
    private LocalDateTime createTime;
}
