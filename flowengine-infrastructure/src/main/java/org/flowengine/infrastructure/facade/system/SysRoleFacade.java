package org.flowengine.infrastructure.facade.system;

import org.flowengine.infrastructure.facade.system.dto.SysRoleDTO;

import java.util.List;
import java.util.Optional;

/**
 * 系统角色防护层
 * <p>
 * 隔离 dromara.system.domain 对核心业务的影响，
 * 提供 FlowEngine 服务所需的最简角色查询接口。
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public interface SysRoleFacade {

    /**
     * 根据角色ID查询角色
     *
     * @param roleId 角色ID
     * @return 角色信息
     */
    Optional<SysRoleDTO> findById(Long roleId);

    /**
     * 根据角色标识查询角色
     *
     * @param roleKey 角色标识
     * @return 角色信息
     */
    Optional<SysRoleDTO> findByRoleKey(String roleKey);

    /**
     * 根据角色ID列表查询角色
     *
     * @param roleIds 角色ID列表
     * @return 角色列表
     */
    List<SysRoleDTO> findByIds(List<Long> roleIds);

    /**
     * 查询所有正常状态的角色
     *
     * @return 角色列表
     */
    List<SysRoleDTO> findAllNormal();

    /**
     * 检查角色是否存在
     *
     * @param roleId 角色ID
     * @return 是否存在
     */
    boolean existsById(Long roleId);

    /**
     * 检查角色是否正常
     *
     * @param roleId 角色ID
     * @return 是否正常
     */
    boolean isNormal(Long roleId);
}
