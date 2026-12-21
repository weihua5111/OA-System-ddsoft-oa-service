package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_space_node")
public class DcimSpaceNodePO extends AssetBasePO {
    private String nodeName;
    private String nodeType;
    private Long parentId;
    private Long rackId;
    private String remark;
}
