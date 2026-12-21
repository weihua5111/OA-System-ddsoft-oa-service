package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** DCIM 四级空间节点；机房/楼层/区域/机柜四级空间挂接，机柜挂末级，U 位仍归机柜；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimSpaceNode extends AssetBaseEntity {
    private String nodeName;
    private String nodeType;
    private Long parentId;
    private Long rackId;
    private String remark;
}
