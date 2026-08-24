package org.flowengine.domain.model.permission.aggregate;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.model.permission.value.MenuType;
import org.flowengine.domain.model.permission.value.VisibleStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 菜单聚合根
 * <p>
 * ⚠️ DDD边界警告：树形结构（children）应使用ID引用，避免边界过大
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class Menu extends AggregateRoot<Menu> {

    private String tenantId;
    private String menuName;
    private Long parentId;
    private Integer orderNum;
    private String path;
    private String component;
    private String perms;
    private String icon;
    private Boolean isFrame;
    private Boolean keepAlive;
    private MenuType menuType;
    private VisibleStatus visible;
    private String remark;
    /** 子菜单ID列表（使用ID引用而非内嵌实体） */
    private Set<Long> childIds = new java.util.HashSet<>();

    public Menu() {}

    @Builder
    public Menu(Long id, LocalDateTime createTime, String createBy,
            LocalDateTime updateTime, String updateBy, Long version,
            Boolean deleted, String tenantId, String menuName, Long parentId,
            Integer orderNum, String path, String component, String perms,
            String icon, Boolean isFrame, Boolean keepAlive, MenuType menuType,
            VisibleStatus visible, String remark) {
        this.id = id;
        this.createTime = createTime;
        this.createBy = createBy;
        this.updateTime = updateTime;
        this.updateBy = updateBy;
        this.version = version;
        this.deleted = deleted;
        this.tenantId = tenantId;
        this.menuName = menuName;
        this.parentId = parentId;
        this.orderNum = orderNum;
        this.path = path;
        this.component = component;
        this.perms = perms;
        this.icon = icon;
        this.isFrame = isFrame;
        this.keepAlive = keepAlive;
        this.menuType = menuType;
        this.visible = visible;
        this.remark = remark;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 事件重放逻辑
    }

    @Override
    protected Class<Menu> getType() {
        return Menu.class;
    }

    // ==================== 业务方法 ====================

    /**
     * 启用菜单
     *
     * @param operator 操作人
     */
    public void enable(String operator) {
        if (this.visible == VisibleStatus.HIDE) {
            this.visible = VisibleStatus.SHOW;
            this.updateAggregate(operator);
        }
    }

    /**
     * 禁用菜单
     *
     * @param operator 操作人
     */
    public void disable(String operator) {
        if (this.visible == VisibleStatus.SHOW) {
            this.visible = VisibleStatus.HIDE;
            this.updateAggregate(operator);
        }
    }

    /**
     * 判断菜单是否可见
     */
    public boolean isVisible() {
        return this.visible == VisibleStatus.SHOW;
    }

    /**
     * 添加子菜单ID引用
     */
    public void addChildId(Long childId) {
        if (childId != null) {
            this.childIds.add(childId);
        }
    }

    /**
     * 移除子菜单ID引用
     */
    public void removeChildId(Long childId) {
        if (childId != null) {
            this.childIds.remove(childId);
        }
    }

    /**
     * 判断是否有子菜单
     */
    public boolean hasChildren() {
        return !this.childIds.isEmpty();
    }

    /**
     * 获取子菜单数量
     */
    public int getChildCount() {
        return this.childIds.size();
    }

    /**
     * 判断是否为目录类型
     */
    public boolean isDirectory() {
        return this.menuType == MenuType.DIRECTORY;
    }

    /**
     * 判断是否为菜单类型
     */
    public boolean isMenu() {
        return this.menuType == MenuType.MENU;
    }

    /**
     * 判断是否为按钮类型
     */
    public boolean isButton() {
        return this.menuType == MenuType.BUTTON;
    }

    /**
     * 更新菜单基本信息
     */
    public void updateBasic(String menuName, String path, String component, String perms, String operator) {
        this.menuName = menuName;
        this.path = path;
        this.component = component;
        this.perms = perms;
        this.updateAggregate(operator);
    }

    /**
     * 更新样式信息
     */
    public void updateStyle(String icon, Integer orderNum, String operator) {
        this.icon = icon;
        this.orderNum = orderNum;
        this.updateAggregate(operator);
    }

    // 显式 getter/setter（JDK 25 + proc=full 兼容）
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getMenuName() { return menuName; }
    public void setMenuName(String menuName) { this.menuName = menuName; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Integer getOrderNum() { return orderNum; }
    public void setOrderNum(Integer orderNum) { this.orderNum = orderNum; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getComponent() { return component; }
    public void setComponent(String component) { this.component = component; }
    public String getPerms() { return perms; }
    public void setPerms(String perms) { this.perms = perms; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public Boolean getIsFrame() { return isFrame; }
    public void setIsFrame(Boolean isFrame) { this.isFrame = isFrame; }
    public Boolean getKeepAlive() { return keepAlive; }
    public void setKeepAlive(Boolean keepAlive) { this.keepAlive = keepAlive; }
    public MenuType getMenuType() { return menuType; }
    public void setMenuType(MenuType menuType) { this.menuType = menuType; }
    public VisibleStatus getVisible() { return visible; }
    public void setVisible(VisibleStatus visible) { this.visible = visible; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Set<Long> getChildIds() { return childIds; }
    public void setChildIds(Set<Long> childIds) { this.childIds = childIds != null ? childIds : new java.util.HashSet<>(); }
}
