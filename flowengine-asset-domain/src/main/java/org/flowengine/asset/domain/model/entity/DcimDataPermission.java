package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** DCIM 数据权限范围；按机房/客户隔离的范围以 JSON 存白名单，租户隔离仍由基础框架统一保证；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimDataPermission extends AssetBaseEntity {
    private String role;
    private String scope;
    private String allowedLocations;
    private String allowedTenants;
}
