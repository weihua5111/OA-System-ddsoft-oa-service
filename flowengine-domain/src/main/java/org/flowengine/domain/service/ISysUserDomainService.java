package org.flowengine.domain.service;

import org.flowengine.domain.service.dto.SysUserDTO;
import org.flowengine.domain.service.dto.SysRoleDTO;

import java.util.List;
import java.util.Optional;

/**
 * 用户领域服务接口
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public interface ISysUserDomainService {

    /**
     * 根据用户名查询用户
     */
    Optional<SysUserDTO> findByUserName(String userName);

    /**
     * 根据用户ID查询用户
     */
    Optional<SysUserDTO> findById(Long userId);

    /**
     * 根据部门ID查询用户列表
     */
    List<SysUserDTO> findByDeptId(Long deptId);

    /**
     * 根据用户ID查询角色ID列表
     */
    List<Long> findRoleIdsByUserId(Long userId);

    /**
     * 根据用户ID查询角色列表
     */
    List<SysRoleDTO> findRolesByUserId(Long userId);
}
