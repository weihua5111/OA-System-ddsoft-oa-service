package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class GroupItem extends AssetBaseEntity {

    private Long groupId;
    private Long assetId;
}
