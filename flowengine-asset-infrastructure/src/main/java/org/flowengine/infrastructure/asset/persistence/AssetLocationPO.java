package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_location")
public class AssetLocationPO extends AssetBasePO {

    private String locationCode;
    private String locationName;
    private Long parentId;
    private Integer level;
    private String isLeaf;
    private String locationType;
    private String locationPath;
    private String address;
    private Long managerUserId;
    private Integer capacity;
    private String isVirtual;
    private Integer sortOrder;
    private String status;
    private String remark;
}
