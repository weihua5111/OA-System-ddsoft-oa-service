package org.flowengine.asset.application.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AssetDetailVO extends AssetInfoVO {

    private String serialNo;
    private String rfidNo;
    private String brandName;
    private String model;
    private String unit;
    private String quantity;
    private String extJson;
    private String deptId;
    private String ownerUserId;
    private String userId;
    private String keeperUserId;
    private String accumulatedDepreciation;
    private String impairment;
    private String remark;
}
