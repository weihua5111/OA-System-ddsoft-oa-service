package org.flowengine.application.role.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 20260324-陈伟华-新增：角色响应 DTO
 *
 * @author ChenWeihua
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
