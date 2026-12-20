package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 位置树。20261219-chenweihua：locationPath 只是冗余展示，真源是 locationId，避免路径漂移后错挂资产。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetLocation extends AssetBaseEntity {

    private String locationCode;
    private String locationName;
    private Long parentId = 0L;
    private Integer level = 1;
    private String isLeaf = "1";
    private String locationType = "room";
    private String locationPath;
    private String address;
    private Long managerUserId;
    private Integer capacity;
    private String isVirtual = "0";
    private Integer sortOrder = 0;
    private String status = "0";
    private String remark;
}
