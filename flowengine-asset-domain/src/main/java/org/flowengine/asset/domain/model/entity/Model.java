package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 型号。20261219-chenweihua：型号编码只在品牌内唯一，跨品牌同码是正常业务。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Model extends AssetBaseEntity {

    private Long brandId;
    private String modelCode;
    private String modelName;
    private String status = "0";
    private String remark;
}
