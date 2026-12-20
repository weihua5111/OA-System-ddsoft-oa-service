package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AssetGroup extends AssetBaseEntity {

    private String groupNo;
    private String groupName;
    private String groupType;
    private Integer assetCount = 0;
    private String status = "0";
    private String remark;
}
