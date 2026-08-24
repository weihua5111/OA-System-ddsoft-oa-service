package org.flowengine.domain.model.oa.menu.query;

import java.io.Serializable;

/**
 * 菜单查询条件对象
 * <p>
 * 用于按菜单类型、部门/关键字等条件查询菜单列表，支持Builder模式链式构建。
 * @author ChenWeihua
 */
public class MenuQueryCriteria implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long menuTypeId;
    private Long parentId;
    private String menuName;
    private Integer menuType;
    private Boolean isShow;
    private String permission;

    public MenuQueryCriteria() {
    }

    public MenuQueryCriteria(Long menuTypeId, Long parentId, String menuName,
                             Integer menuType, Boolean isShow, String permission) {
        this.menuTypeId = menuTypeId;
        this.parentId = parentId;
        this.menuName = menuName;
        this.menuType = menuType;
        this.isShow = isShow;
        this.permission = permission;
    }

    // Builder模式，便于链式构建查询条件
    public static Builder builder() {
        return new Builder();
    }

    public Long getMenuTypeId() {
        return menuTypeId;
    }

    public Long getParentId() {
        return parentId;
    }

    public String getMenuName() {
        return menuName;
    }

    public Integer getMenuType() {
        return menuType;
    }

    public Boolean getIsShow() {
        return isShow;
    }

    public String getPermission() {
        return permission;
    }

    public void setMenuTypeId(Long menuTypeId) {
        this.menuTypeId = menuTypeId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public void setMenuName(String menuName) {
        this.menuName = menuName;
    }

    public void setMenuType(Integer menuType) {
        this.menuType = menuType;
    }

    public void setIsShow(Boolean isShow) {
        this.isShow = isShow;
    }

    public void setPermission(String permission) {
        this.permission = permission;
    }

    public static class Builder {
        private Long menuTypeId;
        private Long parentId;
        private String menuName;
        private Integer menuType;
        private Boolean isShow;
        private String permission;

        public Builder menuTypeId(Long menuTypeId) {
            this.menuTypeId = menuTypeId;
            return this;
        }

        public Builder parentId(Long parentId) {
            this.parentId = parentId;
            return this;
        }

        public Builder menuName(String menuName) {
            this.menuName = menuName;
            return this;
        }

        public Builder menuType(Integer menuType) {
            this.menuType = menuType;
            return this;
        }

        public Builder isShow(Boolean isShow) {
            this.isShow = isShow;
            return this;
        }

        public Builder permission(String permission) {
            this.permission = permission;
            return this;
        }

        public MenuQueryCriteria build() {
            return new MenuQueryCriteria(menuTypeId, parentId, menuName, menuType, isShow, permission);
        }
    }
}
