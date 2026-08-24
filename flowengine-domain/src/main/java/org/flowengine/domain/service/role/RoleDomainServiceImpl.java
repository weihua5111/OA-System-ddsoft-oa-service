package org.flowengine.domain.service.role;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.domain.model.role.aggregate.Role;
import org.flowengine.domain.model.role.value.RoleStatus;
import org.springframework.stereotype.Service;

/**
 * 角色领域服务实现
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
@Service
public class RoleDomainServiceImpl implements RoleDomainService {

    private static final Logger log = LoggerFactory.getLogger(RoleDomainServiceImpl.class);

    @Override
    public Long createRole(String roleName, String roleKey, Integer roleSort, String tenantId, Long operatorUserId) {
        log.debug("创建角色领域对象: roleName={}, tenantId={}", roleName, tenantId);

        Role role = new Role();
        role.setRoleName(roleName);
        role.setRoleKey(roleKey);
        role.setRoleSort(roleSort);
        role.setTenantId(tenantId);
        role.setStatus(RoleStatus.NORMAL);
        role.setDeleted(false);

        return null; // 返回创建后的角色ID，由调用方设置
    }

    @Override
    public void updateRole(Long roleId, String roleName, String roleKey, Integer roleSort, Long operatorUserId) {
        log.debug("更新角色领域对象: roleId={}", roleId);
        // 更新逻辑由调用方执行
    }

    @Override
    public boolean isRoleKeyUnique(String roleKey, Long excludeRoleId) {
        return true; // 由仓储层实际校验
    }

    @Override
    public boolean isRoleNameUnique(String roleName, Long excludeRoleId) {
        return true; // 由仓储层实际校验
    }
}
