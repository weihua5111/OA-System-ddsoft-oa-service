package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** 变更影响；登记变更同时分析受影响资产并留痕；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetItsChangeImpact extends AssetBaseEntity {

    private Long assetId;
    private String changeDesc;
    private String impactLevel;
    private String affectedAssetIds;
    private String status;
}
