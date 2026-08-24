package org.flowengine.domain.model.dept.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.model.dept.value.DeptCategory;
import org.flowengine.domain.model.dept.value.DeptStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 部门聚合根
 * <p>
 * ⚠️ DDD边界警告：树形结构（children）在领域服务中维护
 * ⚠️ 聚合根只包含自身引用（childIds），不内嵌子部门实体
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
@Setter
public class Dept extends AggregateRoot<Dept> {

    private String deptName;
    private String tenantId;
    private Long parentId;
    private String ancestors;
    private Integer orderNum;
    private String leader;
    private String phone;
    private String email;
    private DeptCategory deptCategory;
    private DeptStatus status;
    /** 子部门ID集合（树形结构在领域服务中维护） */
    private Set<Long> childIds = new java.util.HashSet<>();

    public Dept() {}

    public Dept(Long id, String deptName) {
        this.id = id;
        this.deptName = deptName;
    }

    // ==================== 业务方法 ====================

    /**
     * 启用部门
     *
     * @param operator 操作人
     */
    public void enable(String operator) {
        if (this.status == DeptStatus.DISABLED) {
            this.status = DeptStatus.NORMAL;
            this.updateAggregate(operator);
        }
    }

    /**
     * 禁用部门
     *
     * @param operator 操作人
     */
    public void disable(String operator) {
        if (this.status == DeptStatus.NORMAL) {
            this.status = DeptStatus.DISABLED;
            this.updateAggregate(operator);
        }
    }

    /**
     * 判断部门是否已启用
     */
    public boolean isEnabled() {
        return this.status == DeptStatus.NORMAL;
    }

    /**
     * 变更部门负责人
     *
     * @param newLeader 新负责人
     * @param operator 操作人
     */
    public void changeLeader(String newLeader, String operator) {
        this.leader = newLeader;
        this.updateAggregate(operator);
    }

    /**
     * 变更联系方式
     *
     * @param newPhone 新手机号
     * @param newEmail 新邮箱
     * @param operator 操作人
     */
    public void changeContact(String newPhone, String newEmail, String operator) {
        this.phone = newPhone;
        this.email = newEmail;
        this.updateAggregate(operator);
    }

    /**
     * 变更部门名称
     *
     * @param newName 新名称
     * @param operator 操作人
     */
    public void rename(String newName, String operator) {
        this.deptName = newName;
        this.updateAggregate(operator);
    }

    /**
     * 移动部门（变更父部门）
     *
     * @param newParentId 新父部门ID
     * @param newAncestors 新的祖级列表
     * @param operator 操作人
     */
    public void move(Long newParentId, String newAncestors, String operator) {
        this.parentId = newParentId;
        this.ancestors = newAncestors;
        this.updateAggregate(operator);
    }

    /**
     * 添加子部门引用
     *
     * @param childId 子部门ID
     */
    public void addChildId(Long childId) {
        if (childId != null) {
            this.childIds.add(childId);
        }
    }

    /**
     * 移除子部门引用
     *
     * @param childId 子部门ID
     */
    public void removeChildId(Long childId) {
        if (childId != null) {
            this.childIds.remove(childId);
        }
    }

    /**
     * 判断是否有子部门
     */
    public boolean hasChildren() {
        return !this.childIds.isEmpty();
    }

    /**
     * 获取子部门数量
     */
    public int getChildCount() {
        return this.childIds.size();
    }

    /**
     * 判断是否为根部门（父ID为0或空）
     */
    public boolean isRoot() {
        return parentId == null || parentId == 0L;
    }

    /**
     * 判断是否为顶级部门
     */
    public boolean isTopLevel() {
        return isRoot();
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 事件重放逻辑
    }

    @Override
    protected Class<Dept> getType() {
        return Dept.class;
    }

    // 显式 getter/setter（JDK 25 + proc=full 兼容）
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getAncestors() { return ancestors; }
    public void setAncestors(String ancestors) { this.ancestors = ancestors; }
    public Integer getOrderNum() { return orderNum; }
    public void setOrderNum(Integer orderNum) { this.orderNum = orderNum; }
    public String getLeader() { return leader; }
    public void setLeader(String leader) { this.leader = leader; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public DeptCategory getDeptCategory() { return deptCategory; }
    public void setDeptCategory(DeptCategory deptCategory) { this.deptCategory = deptCategory; }
    public DeptStatus getStatus() { return status; }
    public void setStatus(DeptStatus status) { this.status = status; }
    public Set<Long> getChildIds() { return childIds; }
    public void setChildIds(Set<Long> childIds) { this.childIds = childIds != null ? childIds : new java.util.HashSet<>(); }
}
