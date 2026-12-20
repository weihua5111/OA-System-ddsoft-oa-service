package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_group_item")
public class GroupItemPO extends AssetBasePO {

    private Long groupId;
    private Long assetId;
}
