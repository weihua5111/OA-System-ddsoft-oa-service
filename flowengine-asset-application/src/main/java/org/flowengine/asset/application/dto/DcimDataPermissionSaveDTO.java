package org.flowengine.asset.application.dto;


/** DCIM 数据权限范围 写操作入参；record 只做入参，不带业务行为。 */
public record DcimDataPermissionSaveDTO(String role, String scope, String allowedLocations, String allowedTenants) {
}
