package org.flowengine.infrastructure.facade.system;

import org.flowengine.infrastructure.facade.system.dto.SysUserDTO;

import java.util.List;
import java.util.Optional;

/**
 * 系统用户防护层
 * <p>
 * 隔离 dromara.system.domain 对核心业务的影响，
 * 提供 FlowEngine 服务所需的最小用户查询接口。
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public interface SysUserFacade {

    /**
     * 根据用户ID查询用户
     *
     * @param userId 用户ID
     * @return 用户信息
     */
    Optional<SysUserDTO> findById(Long userId);

    /**
     * 根据用户名查询用户
     *
     * @param username 用户名
     * @return 用户信息
     */
    Optional<SysUserDTO> findByUsername(String username);

    /**
     * 根据部门ID查询用户列表
     *
     * @param deptId 部门ID
     * @return 用户列表
     */
    List<SysUserDTO> findByDeptId(Long deptId);

    /**
     * 查询用户角色ID列表
     *
     * @param userId 用户ID
     * @return 角色ID列表
     */
    List<Long> findRoleIdsByUserId(Long userId);

    /**
     * 检查用户是否存在
     *
     * @param userId 用户ID
     * @return 是否存在
     */
    boolean existsById(Long userId);

    /**
     * 检查用户是否正常
     *
     * @param userId 用户ID
     * @return 是否正常
     */
    boolean isNormal(Long userId);

    /**
     * 批量查询用户信息
     *
     * @param userIds 用户ID列表
     * @return 用户列表
     */
    List<SysUserDTO> findByIds(List<Long> userIds);
}
