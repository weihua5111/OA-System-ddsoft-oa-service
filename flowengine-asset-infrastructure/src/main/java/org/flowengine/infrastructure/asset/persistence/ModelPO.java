package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_model")
public class ModelPO extends AssetBasePO {

    private Long brandId;
    private String modelCode;
    private String modelName;
    private String status;
    private String remark;
}
