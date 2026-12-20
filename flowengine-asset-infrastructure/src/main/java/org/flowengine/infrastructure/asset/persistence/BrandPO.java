package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_brand")
public class BrandPO extends AssetBasePO {

    private String brandCode;
    private String brandName;
    private String status;
    private String remark;
}
