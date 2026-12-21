package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_floorplan")
public class DcimFloorplanPO extends AssetBasePO {
    private String drawingName;
    private String siteName;
    private String docJson;
}
