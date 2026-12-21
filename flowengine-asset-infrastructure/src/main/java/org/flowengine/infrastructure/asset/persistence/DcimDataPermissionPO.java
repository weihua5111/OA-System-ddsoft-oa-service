package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_data_permission")
public class DcimDataPermissionPO extends AssetBasePO {
    private String role;
    private String scope;
    private String allowedLocations;
    private String allowedTenants;
}
