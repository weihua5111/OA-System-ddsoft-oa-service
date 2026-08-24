package org.flowengine.system.service;

import org.flowengine.system.domain.vo.SysRoleVo;
import java.util.List;

/**
 * 角色服务接口
 *
 * @author 陈伟华
 * @note 20260410-新增：角色服务接口
 */
public interface ISysRoleService {

    List<SysRoleVo> selectRoleAll();

    SysRoleVo selectRoleById(Long roleId);

    List<SysRoleVo> selectRoleList(SysRoleVo role);

    int insertRole(SysRoleVo role);

    int updateRole(SysRoleVo role);

    int deleteRoleById(Long roleId);

    int deleteRoleByIds(Long[] roleIds);

    int updateRoleAuth(SysRoleVo role);

    int updateRoleStatus(SysRoleVo role);

    int deleteAuthUser(Long userId, Long roleId);

    int insertAuthUsers(Long[] userIds, Long roleId);

    /**
     * 根据用户ID查询角色权限
     *
     * @param userId 用户ID
     * @return 权限列表
     */
    java.util.Set<String> selectRolePermissionByUserId(Long userId);

    /**
     * 根据用户ID查询角色列表
     *
     * @param userId 用户ID
     * @return 角色列表
     */
    List<SysRoleVo> selectRolesByUserId(Long userId);

    /**
     * 通过角色ID串查询角色
     *
     * @param roleIds 角色ID串
     * @return 角色列表信息
     */
    List<SysRoleVo> selectRoleByIds(List<Long> roleIds);
}
