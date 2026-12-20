package org.flowengine.asset.application.vo;

import lombok.Data;

/**
 * 台账行。20261219-chenweihua：金额字段为 String 且无权限时置 null，后端裁剪而非前端隐藏。
 */
@Data
public class AssetInfoVO {
    private String id;
    private String assetNo;
    private String assetName;
    private String categoryId;
    private String categoryName;
    private String deptName;
    private String locationId;
    private String locationPath;
    private String ownerName;
    private String status;
    private String useStatus;
    private String criticality;
    private String originalValue;
    private String netValue;
    private String warrantyEnd;
    private String nextMaintDate;
    private Integer revision;
}
