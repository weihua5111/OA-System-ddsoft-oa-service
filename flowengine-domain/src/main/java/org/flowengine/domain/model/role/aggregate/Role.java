package org.flowengine.domain.model.role.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.model.role.value.DataScope;
import org.flowengine.domain.model.role.value.RoleStatus;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * 角色聚合根
 *
 */
@Getter
@Setter
public class Role extends AggregateRoot<Role> {

    private String tenantId;
    private String roleName;
    private String roleKey;
    private Integer roleSort;
    private Boolean menuCheckStrictly;
    private Boolean deptCheckStrictly;
    private String remark;
    private RoleStatus status;
    private DataScope dataScope;
    private Set<Long> menuIds = new HashSet<>();
    private Set<Long> deptIds = new HashSet<>();

    public Role() {}

    @Override
    public void applyEvent(DomainEvent event) {
        // 事件重放逻辑
    }

    @Override
    protected Class<Role> getType() {
        return Role.class;
    }

    // ==================== 权限管理行为 ====================

    /**
     * 授予菜单权限
     *
     * @param menuId 菜单ID
     * @param operator 操作人
     */
    public void grantMenus(Long menuId, String operator) {
        if (menuId != null) {
            this.menuIds.add(menuId);
            this.updateAggregate(operator);
        }
    }

    /**
     * 批量授予菜单权限
     *
     * @param menuIds 菜单ID集合
     * @param operator 操作人
     */
    public void grantMenus(Set<Long> menuIds, String operator) {
        if (menuIds != null && !menuIds.isEmpty()) {
            this.menuIds.addAll(menuIds);
            this.updateAggregate(operator);
        }
    }

    /**
     * 撤销菜单权限
     *
     * @param menuId 菜单ID
     * @param operator 操作人
     */
    public void revokeMenus(Long menuId, String operator) {
        if (menuId != null) {
            this.menuIds.remove(menuId);
            this.updateAggregate(operator);
        }
    }

    /**
     * 批量撤销菜单权限
     *
     * @param menuIds 菜单ID集合
     * @param operator 操作人
     */
    public void revokeMenus(Set<Long> menuIds, String operator) {
        if (menuIds != null && !menuIds.isEmpty()) {
            this.menuIds.removeAll(menuIds);
            this.updateAggregate(operator);
        }
    }

    /**
     * 清空所有菜单权限
     *
     * @param operator 操作人
     */
    public void clearMenus(String operator) {
        this.menuIds.clear();
        this.updateAggregate(operator);
    }

    /**
     * 授予部门权限
     *
     * @param deptId 部门ID
     * @param operator 操作人
     */
    public void grantDepts(Long deptId, String operator) {
        if (deptId != null) {
            this.deptIds.add(deptId);
            this.updateAggregate(operator);
        }
    }

    /**
     * 批量授予部门权限
     *
     * @param deptIds 部门ID集合
     * @param operator 操作人
     */
    public void grantDepts(Set<Long> deptIds, String operator) {
        if (deptIds != null && !deptIds.isEmpty()) {
            this.deptIds.addAll(deptIds);
            this.updateAggregate(operator);
        }
    }

    /**
     * 撤销部门权限
     *
     * @param deptId 部门ID
     * @param operator 操作人
     */
    public void revokeDepts(Long deptId, String operator) {
        if (deptId != null) {
            this.deptIds.remove(deptId);
            this.updateAggregate(operator);
        }
    }

    /**
     * 批量撤销部门权限
     *
     * @param deptIds 部门ID集合
     * @param operator 操作人
     */
    public void revokeDepts(Set<Long> deptIds, String operator) {
        if (deptIds != null && !deptIds.isEmpty()) {
            this.deptIds.removeAll(deptIds);
            this.updateAggregate(operator);
        }
    }

    /**
     * 验证数据权限范围（**已废弃，零调用方，不要用它做权限判定**）。
     *
     * <p>真实的数据权限实现是 {@code org.flowengine.common.mybatis.enums.DataScopeType}
     * 配合 {@code @DataPermission} 注解与 {@code PlusDataPermissionHandler}：
     * 六个范围值各自带 SpEL SQL 模板（如 DEPT 是 {@code dept_id = 当前用户部门}、
     * DEPT_AND_CHILD_OR_SELF 是 {@code dept_id IN (部门树) OR create_by = 当前用户}），
     * 由 AOP 在 Mapper 调用时拼进 WHERE。
     *
     * <p>本方法是它的一份**不完整死重复**：只处理 ALL/CUSTOM/SELF/DEPT_AND_CHILDREN 四个值，
     * DEPT 与 DEPT_OR_SELF 落到末尾 return false；且聚合根只有 deptIds 集合，
     * 拿不到当前用户部门也拿不到部门树，本就无法正确判定这两个范围。
     * 实测全仓零调用方，库内 sys_role.data_scope 也只用到 1/4/5 三个值。
     *
     * <p>保留而非删除是主人的决定：标注废弃并指向真实现，避免下一个人误把它当权威
     * （审计时就曾误判它是活的安全缺口）。新代码一律走 @DataPermission。
     *
     * @param targetDeptId 目标部门ID
     * @return 是否有权访问（判定不完整，勿用于生产权限决策）
     */
    @Deprecated
    public boolean validateDataScope(Long targetDeptId) {
        if (targetDeptId == null) {
            return false;
        }
        // 全部数据权限
        if (this.dataScope == DataScope.ALL) {
            return true;
        }
        // 自定义数据权限
        if (this.dataScope == DataScope.CUSTOM && this.deptIds.contains(targetDeptId)) {
            return true;
        }
        // 仅本人数据权限
        if (this.dataScope == DataScope.SELF) {
            return true;
        }
        // 仅所在部门及下级部门
        if (this.dataScope == DataScope.DEPT_AND_CHILDREN && this.deptIds.contains(targetDeptId)) {
            return true;
        }
        return false;
    }

    // ==================== 状态变更行为 ====================

    /**
     * 启用角色
     *
     * @param operator 操作人
     */
    public void enable(String operator) {
        if (this.status == RoleStatus.DISABLED) {
            this.status = RoleStatus.NORMAL;
            this.updateAggregate(operator);
        }
    }

    /**
     * 禁用角色
     *
     * @param operator 操作人
     */
    public void disable(String operator) {
        if (this.status == RoleStatus.NORMAL) {
            this.status = RoleStatus.DISABLED;
            this.updateAggregate(operator);
        }
    }

    /**
     * 判断角色是否已启用
     */
    public boolean isEnabled() {
        return this.status == RoleStatus.NORMAL;
    }

    // 显式 getter/setter（JDK 25 + proc=full 兼容）
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public Integer getRoleSort() { return roleSort; }
    public void setRoleSort(Integer roleSort) { this.roleSort = roleSort; }
    public Boolean getMenuCheckStrictly() { return menuCheckStrictly; }
    public void setMenuCheckStrictly(Boolean menuCheckStrictly) { this.menuCheckStrictly = menuCheckStrictly; }
    public Boolean getDeptCheckStrictly() { return deptCheckStrictly; }
    public void setDeptCheckStrictly(Boolean deptCheckStrictly) { this.deptCheckStrictly = deptCheckStrictly; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public RoleStatus getStatus() { return status; }
    public void setStatus(RoleStatus status) { this.status = status; }
    public DataScope getDataScope() { return dataScope; }
    public void setDataScope(DataScope dataScope) { this.dataScope = dataScope; }
    public Set<Long> getMenuIds() { return menuIds; }
    public void setMenuIds(Set<Long> menuIds) { this.menuIds = menuIds; }
    public Set<Long> getDeptIds() { return deptIds; }
    public void setDeptIds(Set<Long> deptIds) { this.deptIds = deptIds; }
}
