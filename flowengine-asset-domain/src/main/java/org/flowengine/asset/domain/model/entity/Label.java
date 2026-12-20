package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 标签与重打记录。20261219-chenweihua：重打写新行并把旧行置 INVALID，历史行不 UPDATE 成同一张标签。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Label extends AssetBaseEntity {

    private Long assetId;
    private String labelNo;
    private String labelType = "QRCODE";
    private String isPrimary = "0";
    private String status = "ACTIVE";
    private String reason;
    private String qrPayload;
}
