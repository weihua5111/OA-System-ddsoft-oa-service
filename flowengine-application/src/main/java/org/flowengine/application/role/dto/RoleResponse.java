package org.flowengine.application.role.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 新增：角色响应 DTO
 *
 */
@Data
@Builder
public class RoleResponse {

    private Long roleId;
    private String tenantId;
    private String roleName;
    private String roleKey;
    private Integer roleSort;
    private String dataScope;
    private Boolean menuCheckStrictly;
    private Boolean deptCheckStrictly;
    private String status;
    private String remark;
    private Set<Long> menuIds;
    private Set<Long> deptIds;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
