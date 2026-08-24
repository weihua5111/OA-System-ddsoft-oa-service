package org.flowengine.infrastructure.facade.system.dto;

import java.io.Serial;
import java.io.Serializable;

/**
 * 系统用户DTO（防腐层使用）
 * <p>
 * 隔离 dromara.system.domain 对核心业务的影响，
 * 仅暴露FlowEngine 服务所需的最小字段集合
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public record SysUserDTO(
    Long userId,
    String username,
    String nickname,
    String email,
    String phone,
    Long deptId,
    String deptName,
    Integer status,
    Long tenantId
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 判断用户是否正常状态
     */
    public boolean isNormal() {
        return status != null && status == 0;
    }

    /**
     * 判断是否为管理员
     */
    public boolean isAdmin() {
        return userId != null && userId == 1L;
    }
}
