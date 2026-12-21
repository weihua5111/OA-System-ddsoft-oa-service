package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 数据权限范围 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimDataPermissionVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String role;
    private String scope;
    private String allowedLocations;
    private String allowedTenants;
}
