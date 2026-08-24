package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.NewtabAppVo;

import java.util.List;

/**
 * 应用权限Service接口
 * 20260515-陈伟华-应用权限管理业务逻辑层
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
public interface INewtabAppPermissionService {

    /**
     * 保存应用权限
     * 20260515-陈伟华-保存应用的用户、部门、角色权限
     *
     * @param appId 应用ID
     * @param userIds 用户ID列表
     * @param deptIds 部门ID列表
     * @param roleIds 角色ID列表
     * @return 是否成功
     */
    boolean savePermissions(Long appId, List<Long> userIds, List<Long> deptIds, List<Long> roleIds);

    /**
     * 删除应用权限
     * 20260515-陈伟华-删除应用的所有权限配置
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean deletePermissions(Long appId);

    /**
     * 查询应用权限
     * 20260515-陈伟华-查询应用配置的权限列表
     *
     * @param appId 应用ID
     * @return 权限配置
     */
    PermissionConfig getPermissions(Long appId);

    /**
     * 检查用户是否有应用权限
     * 20260515-陈伟华-判断当前用户是否有权限访问该应用
     *
     * @param appId 应用ID
     * @return 是否有权限
     */
    boolean hasPermission(Long appId);

    /**
     * 过滤用户有权限的应用列表
     * 20260515-陈伟华-根据用户权限过滤应用列表
     *
     * @param apps 应用列表
     * @return 过滤后的应用列表
     */
    List<NewtabAppVo> filterByPermission(List<NewtabAppVo> apps);

    /**
     * 权限配置记录
     * 20260515-陈伟华-应用权限配置数据结构
     */
    record PermissionConfig(
            List<Long> userIds,
            List<Long> deptIds,
            List<Long> roleIds
    ) {}
}
