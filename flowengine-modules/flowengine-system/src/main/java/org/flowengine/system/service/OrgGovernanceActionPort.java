package org.flowengine.system.service;

import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.bo.SysPostBo;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.domain.SysUserRole;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.domain.vo.SysPostVo;
import org.flowengine.system.domain.vo.SysRoleVo;
import org.flowengine.system.domain.vo.SysUserVo;

import java.util.List;
import java.util.Map;

/**
 * 组织治理 Action 端口（D0-02-01）：部门/岗位/用户/角色统一 Action Mesh 入口。
 *
 * <p>传统 Controller 与 AI/Agent 共用同一实现；写操作统一校验权限、租户、
 * 数据范围并产出标准 Outbox 事件。</p>
 */
public interface OrgGovernanceActionPort {

    SysDeptVo queryDept(Long deptId);

    List<SysDeptVo> listDept(SysDeptBo bo);

    Map<String, Object> createDept(SysDeptBo bo);

    Map<String, Object> updateDept(SysDeptBo bo);

    Map<String, Object> deleteDept(Long deptId);

    SysPostVo queryPost(Long postId);

    List<SysPostVo> listPost(SysPostBo bo);

    Map<String, Object> createPost(SysPostBo bo);

    Map<String, Object> updatePost(SysPostBo bo);

    Map<String, Object> deletePosts(List<Long> postIds);

    SysUserVo queryUser(Long userId);

    SysRoleVo queryRole(Long roleId);

    List<SysRoleVo> listRole(SysRoleBo bo);

    Map<String, Object> createUser(SysUserBo bo);

    Map<String, Object> updateUser(SysUserBo bo);

    Map<String, Object> deleteUsers(Long[] userIds);

    Map<String, Object> changeUserStatus(Long userId, String status);

    Map<String, Object> resetUserPwd(Long userId, String rawPassword);

    Map<String, Object> grantUserRoles(Long userId, Long[] roleIds);

    Map<String, Object> createRole(SysRoleBo bo);

    Map<String, Object> updateRole(SysRoleBo bo);

    Map<String, Object> deleteRoles(List<Long> roleIds);

    Map<String, Object> changeRoleStatus(Long roleId, String status);

    Map<String, Object> saveRoleDataScope(SysRoleBo bo);

    Map<String, Object> grantRoleUsers(Long roleId, Long[] userIds);

    Map<String, Object> cancelRoleUsers(Long roleId, Long[] userIds);

    Map<String, Object> cancelRoleUser(SysUserRole userRole);
}
