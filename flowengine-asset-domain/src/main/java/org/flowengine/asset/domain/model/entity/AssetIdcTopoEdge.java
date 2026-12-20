package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** 拓扑边；引用资产 ID，删除资产不级联由前端按 ID 渲染；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcTopoEdge extends AssetBaseEntity {

    private Long fromAssetId;
    private Long toAssetId;
    private String edgeType;
    private String label;
}
