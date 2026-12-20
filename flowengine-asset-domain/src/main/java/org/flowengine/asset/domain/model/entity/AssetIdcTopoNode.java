package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 拓扑节点；坐标为应用层持久化，边按资产 ID 引用容错；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcTopoNode extends AssetBaseEntity {

    private Long assetId;
    private BigDecimal posX;
    private BigDecimal posY;
    private String status;
}
