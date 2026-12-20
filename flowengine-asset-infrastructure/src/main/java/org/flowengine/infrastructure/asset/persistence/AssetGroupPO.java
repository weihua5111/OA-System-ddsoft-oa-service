package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_group")
public class AssetGroupPO extends AssetBasePO {

    private String groupNo;
    private String groupName;
    private String groupType;
    private String status;
    private String remark;
}
