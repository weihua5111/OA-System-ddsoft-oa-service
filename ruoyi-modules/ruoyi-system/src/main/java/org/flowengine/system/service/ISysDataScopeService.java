package org.flowengine.system.service;

/**
 * 通用 数据权限 服务
 *
 * @author 陈伟华
 */
public interface ISysDataScopeService {

    /**
     * 获取角色自定义权限
     *
     * @param roleId 角色id
     * @return 部门id组
     */
    String getRoleCustom(Long roleId);

    /**
     * 获取部门及以下权限
     *
     * @param deptId 部门id
     * @return 部门id组
     */
    String getDeptAndChild(Long deptId);

    /**
     * 【2026-08-09 缓存一致】主动刷新"部门及以下权限"缓存。
     * 部门信息（name/status/ancestors）变更或新增部门后应主动重算并写入 Redis，
     * 避免下次 getDeptAndChild 穿透到 DB。
     *
     * @param deptId 部门ID
     */
    void primeDeptAndChildCache(Long deptId);

}
