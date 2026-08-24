package org.flowengine.domain.service;

import org.flowengine.domain.service.dto.SysRoleDTO;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 角色领域服务接口
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public interface ISysRoleDomainService {

    /**
     * 根据用户ID查询角色权限标识列表
     */
    Set<String> selectRolePermissionByUserId(Long userId);

    /**
     * 根据用户ID查询角色列表
     */
    List<SysRoleDTO> findRolesByUserId(Long userId);

    /**
     * 根据角色ID查询
     */
    Optional<SysRoleDTO> findById(Long roleId);

    /**
     * 根据角色ID列表批量查询
     */
    List<SysRoleDTO> findByIds(List<Long> roleIds);
}
