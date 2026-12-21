package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** DCIM 机房图纸文档；图形元素以 JSON 存于 docJson，避免为每种图元建表；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimFloorplan extends AssetBaseEntity {
    private String drawingName;
    private String siteName;
    private String docJson;
}
