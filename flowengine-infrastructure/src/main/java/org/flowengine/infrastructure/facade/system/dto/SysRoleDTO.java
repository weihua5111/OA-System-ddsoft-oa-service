package org.flowengine.infrastructure.facade.system.dto;

import java.io.Serial;
import java.io.Serializable;

/**
 * 系统角色DTO（防腐层使用）
 * <p>
 * 隔离 dromara.system.domain 对核心业务的影响，
 * 仅暴露FlowEngine 服务所需的最小字段集合
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public record SysRoleDTO(
    Long roleId,
    String roleName,
    String roleKey,
    Integer roleSort,
    Integer dataScope,
    Integer status,
    Long tenantId
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 判断角色是否正常状态
     */
    public boolean isNormal() {
        return status != null && status == 0;
    }

    /**
     * 判断是否为超管角色
     */
    public boolean isSuperAdmin() {
        return roleKey != null && "admin".equals(roleKey);
    }
}
