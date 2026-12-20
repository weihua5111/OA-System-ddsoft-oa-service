package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class Brand extends AssetBaseEntity {

    private String brandCode;
    private String brandName;
    private String status = "0";
    private String remark;
}
