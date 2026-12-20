package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** CMDB 依赖；影响分析正向遍历 DEPEND_ON 边并防环；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetItsCiRelation extends AssetBaseEntity {

    private Long fromAssetId;
    private Long toAssetId;
    private String relationType;
    private String status;
}
