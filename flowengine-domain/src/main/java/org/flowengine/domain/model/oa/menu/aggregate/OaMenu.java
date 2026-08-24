package org.flowengine.domain.model.oa.menu.aggregate;

import lombok.*;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.model.oa.menu.event.MenuCreatedEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * OA菜单聚合根
 * <p>
 * ⚠️ DDD警告：聚合根的Setter已私有化，仅供MyBatis-Plus框架通过构造器使用
 * ⚠️ 业务代码禁止直接调用setter，应使用领域方法修改状态
 *
 * 职责：
 * - 封装菜单的完整业务行为
 * - 保证菜单实体的业务一致性
 * - 管理子菜单集合
 *
 * @author ChenWeihua
 */
@Getter
public class OaMenu extends AggregateRoot<OaMenu> {

    // 显式无参构造器（JDK 25 + proc=full 两阶段编译兼容，确保MyBatis-Plus和Builder能正常工作）
    public OaMenu() {
    }

    // 显式全参构造器（JDK 25 + proc=full兼容，替代@AllArgsConstructor）
    protected OaMenu(Long menuTypeId, Long parentId, String parentIds, String menuName,
                    String path, String component, String href, String icon,
                    Boolean isShow, String permission, Integer sort, Integer menuType,
                    Integer status, String target, String routeName, Boolean cacheRoute,
                    Boolean multiTab, String i18nKey, Integer verifyType, String verifyPassword,
                    Long contextMenuId, String backgroundColor, String fontSize, String extData,
                    List<Long> childIds, String createBy, LocalDateTime createTime,
                    String updateBy, LocalDateTime updateTime, Boolean delFlag, String remark) {
        this.menuTypeId = menuTypeId;
        this.parentId = parentId;
        this.parentIds = parentIds;
        this.menuName = menuName;
        this.path = path;
        this.component = component;
        this.href = href;
        this.icon = icon;
        this.isShow = isShow;
        this.permission = permission;
        this.sort = sort;
        this.menuType = menuType;
        this.status = status;
        this.target = target;
        this.routeName = routeName;
        this.cacheRoute = cacheRoute;
        this.multiTab = multiTab;
        this.i18nKey = i18nKey;
        this.verifyType = verifyType;
        this.verifyPassword = verifyPassword;
        this.contextMenuId = contextMenuId;
        this.backgroundColor = backgroundColor;
        this.fontSize = fontSize;
        this.extData = extData;
        this.childIds = childIds != null ? childIds : new ArrayList<>();
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
        this.remark = remark;
    }

    /** 菜单类型ID（关联菜单分类） */
    private Long menuTypeId;

    /** 父菜单ID */
    private Long parentId;

    /** 所有父级ID（逗号分隔，用于快速查询） */
    private String parentIds;

    /** 菜单名称 */
    private String menuName;

    /** 路由路径 */
    private String path;

    /** 组件路径 */
    private String component;

    /** 链接地址（外部链接时使用） */
    private String href;

    /** 菜单图标 */
    private String icon;

    /** 是否显示（0-隐藏 1-显示） */
    private Boolean isShow;

    /** 权限标识 */
    private String permission;

    /** 排序号 */
    private Integer sort;

    /** 菜单类型（0-目录 1-菜单 2-按钮 3-链接） */
    private Integer menuType;

    /** 状态（0-正常 1-禁用） */
    private Integer status;

    /** 打开方式（mainFrame/_blank/_self等） */
    private String target;

    /** 路由名称 */
    private String routeName;

    /** 是否缓存路由（0-否 1-是） */
    private Boolean cacheRoute;

    /** 是否支持多页签（0-否 1-是） */
    private Boolean multiTab;

    /** 国际化key */
    private String i18nKey;

    /** 菜单验证类型（0-无验证 1-密码验证 2-用户验证 3-部门验证 4-角色验证） */
    private Integer verifyType;

    /** 验证密码（加密存储） */
    private String verifyPassword;

    /** 右键菜单ID */
    private Long contextMenuId;

    /** 背景颜色 */
    private String backgroundColor;

    /** 字体大小 */
    private String fontSize;

    /** 扩展数据（JSON格式） */
    private String extData;

    /** 子菜单ID列表（使用ID引用而非内嵌实体，避免边界过大） */
    private List<Long> childIds = new ArrayList<>();

    /** 子菜单对象列表（由应用服务层填充，用于树形结构构建） */
    private transient List<OaMenu> children;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志（0-正常 1-删除） */
    private Boolean delFlag;

    /** 备注 */
    private String remark;

    // ==================== 显式 Getter（JDK 25 + proc=full 两阶段编译修复） ====================
    // Lombok @Getter 在 JDK 25 + proc=full 两阶段编译下，对"字段在无参构造器之后声明"的类处理异常
    // 因此在此处显式声明所有 getter，确保编译正常

    public Long getId() { return id; }
    public Long getMenuTypeId() { return menuTypeId; }
    public Long getParentId() { return parentId; }
    public String getParentIds() { return parentIds; }
    public String getMenuName() { return menuName; }
    public String getPath() { return path; }
    public String getComponent() { return component; }
    public String getHref() { return href; }
    public String getIcon() { return icon; }
    public Boolean getIsShow() { return isShow; }
    public String getPermission() { return permission; }
    public Integer getSort() { return sort; }
    public Integer getMenuType() { return menuType; }
    public Integer getStatus() { return status; }
    public String getTarget() { return target; }
    public String getRouteName() { return routeName; }
    public Boolean getCacheRoute() { return cacheRoute; }
    public Boolean getMultiTab() { return multiTab; }
    public String getI18nKey() { return i18nKey; }
    public Integer getVerifyType() { return verifyType; }
    public String getVerifyPassword() { return verifyPassword; }
    public Long getContextMenuId() { return contextMenuId; }
    public String getBackgroundColor() { return backgroundColor; }
    public String getFontSize() { return fontSize; }
    public String getExtData() { return extData; }
    public List<Long> getChildIds() { return childIds; }
    public String getCreateBy() { return createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public String getUpdateBy() { return updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public Boolean getDelFlag() { return delFlag; }
    public String getRemark() { return remark; }

    /**
     * 包级私有全参构造器
     * <p>
     * ⚠️ 供MyBatis-Plus框架使用，通过构造器模式填充数据
     * ⚠️ 业务代码禁止直接调用此构造器，应使用静态工厂方法
     */
    OaMenu(
            Long id,
            Long menuTypeId,
            Long parentId,
            String parentIds,
            String menuName,
            String path,
            String component,
            String href,
            String icon,
            Boolean isShow,
            String permission,
            Integer sort,
            Integer menuType,
            String target,
            Integer status,
            String routeName,
            Boolean cacheRoute,
            Boolean multiTab,
            String i18nKey,
            Integer verifyType,
            String verifyPassword,
            Long contextMenuId,
            String backgroundColor,
            String fontSize,
            String extData,
            List<OaMenu> children,
            String createBy,
            LocalDateTime createTime,
            String updateBy,
            LocalDateTime updateTime,
            Boolean delFlag,
            String remark,
            Long version,
            Boolean deleted
    ) {
        this.id = id;
        this.menuTypeId = menuTypeId;
        this.parentId = parentId;
        this.parentIds = parentIds;
        this.menuName = menuName;
        this.path = path;
        this.component = component;
        this.href = href;
        this.icon = icon;
        this.isShow = isShow;
        this.permission = permission;
        this.sort = sort;
        this.menuType = menuType;
        this.target = target;
        this.status = status;
        this.routeName = routeName;
        this.cacheRoute = cacheRoute;
        this.multiTab = multiTab;
        this.i18nKey = i18nKey;
        this.verifyType = verifyType;
        this.verifyPassword = verifyPassword;
        this.contextMenuId = contextMenuId;
        this.backgroundColor = backgroundColor;
        this.fontSize = fontSize;
        this.extData = extData;
        this.childIds = childIds != null ? childIds : new ArrayList<>();
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
        this.remark = remark;
        this.version = version;
        this.deleted = deleted;
    }

    // ==================== 业务方法 ====================

    /**
     * 创建菜单
     */
    public void create(String operator) {
        this.initAggregate(operator);
        this.delFlag = false;
        this.isShow = true;
        this.cacheRoute = true;
        this.multiTab = true;
        this.sort = 30;
    }

    /**
     * 更新菜单基本信息
     */
    public void updateBasic(String menuName, Integer sort, String operator) {
        this.menuName = menuName;
        this.sort = sort;
        this.updateAggregate(operator);
    }

    /**
     * 更新菜单路由信息
     */
    public void updateRoute(String path, String component, String routeName, String i18nKey, String operator) {
        this.path = path;
        this.component = component;
        this.routeName = routeName;
        this.i18nKey = i18nKey;
        this.updateAggregate(operator);
    }

    /**
     * 更新菜单样式
     */
    public void updateStyle(String icon, String backgroundColor, String fontSize, String operator) {
        this.icon = icon;
        this.backgroundColor = backgroundColor;
        this.fontSize = fontSize;
        this.updateAggregate(operator);
    }

    /**
     * 更新权限配置
     */
    public void updatePermission(String permission, Integer verifyType, String verifyPassword, String operator) {
        this.permission = permission;
        this.verifyType = verifyType;
        this.verifyPassword = verifyPassword;
        this.updateAggregate(operator);
    }

    /**
     * 设置显示状态
     */
    public void setShowStatus(Boolean isShow) {
        this.isShow = isShow;
    }

    /**
     * 设置右键菜单
     */
    public void setContextMenu(Long contextMenuId) {
        this.contextMenuId = contextMenuId;
    }

    /**
     * 添加子菜单引用
     */
    public void addChildId(Long childMenuId) {
        if (childMenuId != null && !this.childIds.contains(childMenuId)) {
            this.childIds.add(childMenuId);
        }
    }

    /**
     * 移除子菜单引用
     */
    public void removeChildId(Long childMenuId) {
        if (childMenuId != null) {
            this.childIds.remove(childMenuId);
        }
    }

    /**
     * 判断是否为目录
     */
    public boolean isDirectory() {
        return menuType != null && menuType == 0;
    }

    /**
     * 判断是否为菜单
     */
    public boolean isMenu() {
        return menuType != null && menuType == 1;
    }

    /**
     * 判断是否为按钮
     */
    public boolean isButton() {
        return menuType != null && menuType == 2;
    }

    /**
     * 判断是否为链接
     */
    public boolean isLink() {
        return menuType != null && menuType == 3;
    }

    /**
     * 判断是否有子菜单（通过ID引用判断）
     */
    public boolean hasChildren() {
        return childIds != null && !childIds.isEmpty();
    }

    /**
     * 获取子菜单数量
     */
    public int getChildCount() {
        return childIds != null ? childIds.size() : 0;
    }

    /**
     * 获取子菜单对象列表（用于树形结构构建）
     */
    public List<OaMenu> getChildren() {
        return children;
    }

    /**
     * 设置子菜单对象列表
     */
    public void setChildren(List<OaMenu> children) {
        this.children = children;
    }

    /**
     * 是否为根菜单（父ID为0或空）
     */
    public boolean isRoot() {
        return parentId == null || parentId == 0L;
    }

    /**
     * 启用菜单（设为显示）
     *
     * @param operator 操作人
     */
    public void enable(String operator) {
        this.isShow = true;
        this.updateAggregate(operator);
    }

    /**
     * 禁用菜单（设为隐藏）
     *
     * @param operator 操作人
     */
    public void disable(String operator) {
        this.isShow = false;
        this.updateAggregate(operator);
    }

    // ==================== 状态相关业务方法（基于 status 字段） ====================

    /**
     * 是否为启用状态
     */
    public boolean isEnabled() {
        return status != null && status == 0;
    }

    /**
     * 是否为禁用状态
     */
    public boolean isDisabled() {
        return !isEnabled();
    }

    /**
     * 启用菜单
     */
    public void setEnabled() {
        this.status = 0;
    }

    /**
     * 禁用菜单
     */
    public void setDisabled() {
        this.status = 1;
    }

    /**
     * 判断是否需要密码验证
     * verifyType = 1 表示需要密码验证
     */
    public boolean requiresPasswordVerification() {
        return verifyType != null && verifyType == 1;
    }

    // ==================== 领域方法：创建副本 ====================

    /**
     * 创建带有所选子菜单ID的引用副本
     * 用于领域服务构建菜单树
     *
     * @param childIds 子菜单ID列表
     * @return 新的OaMenu实例
     */
    public OaMenu withChildren(List<Long> childIds) {
        return OaMenu.builder()
                .id(this.id)
                .menuTypeId(this.menuTypeId)
                .parentId(this.parentId)
                .parentIds(this.parentIds)
                .menuName(this.menuName)
                .path(this.path)
                .component(this.component)
                .href(this.href)
                .icon(this.icon)
                .isShow(this.isShow)
                .permission(this.permission)
                .sort(this.sort)
                .menuType(this.menuType)
                .status(this.status)
                .target(this.target)
                .routeName(this.routeName)
                .cacheRoute(this.cacheRoute)
                .multiTab(this.multiTab)
                .i18nKey(this.i18nKey)
                .verifyType(this.verifyType)
                .verifyPassword(this.verifyPassword)
                .contextMenuId(this.contextMenuId)
                .backgroundColor(this.backgroundColor)
                .fontSize(this.fontSize)
                .extData(this.extData)
                .childIds(childIds != null ? childIds : new ArrayList<>())
                .createBy(this.createBy)
                .createTime(this.createTime)
                .updateBy(this.updateBy)
                .updateTime(this.updateTime)
                .delFlag(this.delFlag)
                .remark(this.remark)
                .version(this.version)
                .deleted(this.deleted)
                .build();
    }

    /**
     * 创建完整的副本
     * 用于菜单复制功能
     *
     * @param operator 操作人
     * @param newMenuTypeId 新的菜单类型ID
     * @return 新的OaMenu实例
     */
    public OaMenu copy(String operator, Long newMenuTypeId) {
        return OaMenu.builder()
                .menuTypeId(newMenuTypeId)
                .parentId(this.parentId)
                .parentIds(this.parentIds)
                .menuName(this.menuName)
                .path(this.path)
                .component(this.component)
                .href(this.href)
                .icon(this.icon)
                .isShow(this.isShow)
                .permission(this.permission)
                .sort(this.sort)
                .menuType(this.menuType)
                .target(this.target)
                .routeName(this.routeName)
                .cacheRoute(this.cacheRoute)
                .multiTab(this.multiTab)
                .i18nKey(this.i18nKey)
                .verifyType(this.verifyType)
                .verifyPassword(this.verifyPassword)
                .backgroundColor(this.backgroundColor)
                .fontSize(this.fontSize)
                .extData(this.extData)
                .remark(this.remark)
                .build();
    }

    // ==================== MyBatis-Plus 需要的无参构造器 ====================
    // ⚠️ 业务代码禁止使用此构造器，应使用 Builder 或静态工厂方法
    // 注意：已经在前面声明了无参构造器

    /**
     * 静态builder方法（解决Lombok与MyBatis-Plus兼容）
     */
    public static OaMenuBuilder builder() {
        return new OaMenuBuilder();
    }

    // ==================== 公共 setter（供跨包领域服务使用） ====================
    // ⚠️ 业务层代码（Controller、Application Service）应使用领域方法，不能直接调用 setter

    public void setId(Long id) { this.id = id; }
    /** 别名：兼容旧代码使用 getMenuId/setMenuId */
    public Long getMenuId() { return this.id; }
    public void setMenuId(Long id) { this.id = id; }
    public void setMenuTypeId(Long menuTypeId) { this.menuTypeId = menuTypeId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public void setParentIds(String parentIds) { this.parentIds = parentIds; }
    public void setMenuName(String menuName) { this.menuName = menuName; }
    public void setPath(String path) { this.path = path; }
    public void setComponent(String component) { this.component = component; }
    public void setHref(String href) { this.href = href; }
    public void setIcon(String icon) { this.icon = icon; }
    public void setIsShow(Boolean isShow) { this.isShow = isShow; }
    public void setPermission(String permission) { this.permission = permission; }
    public void setSort(Integer sort) { this.sort = sort; }
    public void setMenuType(Integer menuType) { this.menuType = menuType; }
    public void setStatus(Integer status) { this.status = status; }
    public void setTarget(String target) { this.target = target; }
    public void setRouteName(String routeName) { this.routeName = routeName; }
    public void setCacheRoute(Boolean cacheRoute) { this.cacheRoute = cacheRoute; }
    public void setMultiTab(Boolean multiTab) { this.multiTab = multiTab; }
    public void setI18nKey(String i18nKey) { this.i18nKey = i18nKey; }
    public void setVerifyType(Integer verifyType) { this.verifyType = verifyType; }
    public void setVerifyPassword(String verifyPassword) { this.verifyPassword = verifyPassword; }
    public void setContextMenuId(Long contextMenuId) { this.contextMenuId = contextMenuId; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
    public void setFontSize(String fontSize) { this.fontSize = fontSize; }
    public void setExtData(String extData) { this.extData = extData; }
    public void setRemark(String remark) { this.remark = remark; }
    public void setChildIds(List<Long> childIds) { this.childIds = childIds != null ? childIds : new ArrayList<>(); }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public void setDelFlag(Boolean delFlag) { this.delFlag = delFlag; }

    // ==================== 聚合根类型和事件溯源 ====================

    @Override
    protected Class<OaMenu> getType() {
        return OaMenu.class;
    }

    /**
     * 20260409-ChenWeihua-新增：创建菜单并发布创建事件
     */
    public static OaMenu create(String menuName, Long parentId, Integer orderNum,
                               String path, String component, String menuType,
                               Boolean visible, Boolean isCache, String perms,
                               String icon, String tenantId, String createBy) {
        OaMenu menu = OaMenu.builder()
                .menuName(menuName)
                .parentId(parentId)
                .sort(orderNum)
                .path(path)
                .component(component)
                .menuType(Objects.equals(menuType, "M") ? 0 : Objects.equals(menuType, "C") ? 1 : 2)
                .isShow(visible)
                .cacheRoute(isCache)
                .permission(perms)
                .icon(icon)
                .status(0)
                .build();
        menu.initAggregate(createBy);
        menu.setDelFlag(false);

        // 20260409-ChenWeihua-新增：注册菜单创建事件
        MenuCreatedEvent event = MenuCreatedEvent.builder()
                .source(menu)
                .aggregateId(menu.getId())
                .version(menu.getVersion())
                .menuName(menuName)
                .parentId(parentId)
                .orderNum(orderNum)
                .path(path)
                .component(component)
                .menuType(menuType)
                .visible(visible)
                .isCache(isCache)
                .perms(perms)
                .icon(icon)
                .tenantId(tenantId)
                .createdBy(createBy)
                .build();
        menu.registerEvent(event);

        return menu;
    }

    // ==================== 事件溯源：事件重放方法 ====================

    /**
     * 20260409-ChenWeihua-新增：应用领域事件到菜单聚合根
     */
    @Override
    public void applyEvent(DomainEvent event) {
        if (event == null) {
            return;
        }

        if (event instanceof MenuCreatedEvent createdEvent) {
            applyMenuCreatedEvent(createdEvent);
        }
    }

    /**
     * 20260409-ChenWeihua-新增：应用菜单创建事件
     */
    private void applyMenuCreatedEvent(MenuCreatedEvent event) {
        // 类型转换：String -> Long
        if (event.getAggregateId() != null) {
            this.id = Long.parseLong(event.getAggregateId());
        }
        this.menuName = event.getMenuName();
        this.parentId = event.getParentId();
        this.path = event.getPath();
        this.component = event.getComponent();
        this.icon = event.getIcon();
        this.permission = event.getPerms();
        this.sort = event.getOrderNum();
        this.isShow = event.getVisible();
        this.cacheRoute = event.getIsCache();
        this.version = event.getVersion();
    }

    // ==================== OaMenuBuilder 手动实现（JDK 25 + proc=full兼容）====================
    public static class OaMenuBuilder {
        private Long id = null;
        private Long menuTypeId = null;
        private Long parentId = null;
        private String parentIds = null;
        private String menuName = null;
        private String path = null;
        private String component = null;
        private String href = null;
        private String icon = null;
        private Boolean isShow = null;
        private String permission = null;
        private Integer sort = null;
        private Integer menuType = null;
        private Integer status = null;
        private String target = null;
        private String routeName = null;
        private Boolean cacheRoute = null;
        private Boolean multiTab = null;
        private String i18nKey = null;
        private Integer verifyType = null;
        private String verifyPassword = null;
        private Long contextMenuId = null;
        private String backgroundColor = null;
        private String fontSize = null;
        private String extData = null;
        private List<Long> childIds = null;
        private List<OaMenu> children = null;
        private String createBy = null;
        private LocalDateTime createTime = null;
        private String updateBy = null;
        private LocalDateTime updateTime = null;
        private Boolean delFlag = null;
        private String remark = null;
        private String create_time = null;
        private String update_time = null;
        private Long version = null;
        private Boolean deleted = null;

        public OaMenuBuilder id(Long id) { this.id = id; return this; }
        public OaMenuBuilder menuTypeId(Long menuTypeId) { this.menuTypeId = menuTypeId; return this; }
        public OaMenuBuilder parentId(Long parentId) { this.parentId = parentId; return this; }
        public OaMenuBuilder parentIds(String parentIds) { this.parentIds = parentIds; return this; }
        public OaMenuBuilder menuName(String menuName) { this.menuName = menuName; return this; }
        public OaMenuBuilder path(String path) { this.path = path; return this; }
        public OaMenuBuilder component(String component) { this.component = component; return this; }
        public OaMenuBuilder href(String href) { this.href = href; return this; }
        public OaMenuBuilder icon(String icon) { this.icon = icon; return this; }
        public OaMenuBuilder isShow(Boolean isShow) { this.isShow = isShow; return this; }
        public OaMenuBuilder permission(String permission) { this.permission = permission; return this; }
        public OaMenuBuilder sort(Integer sort) { this.sort = sort; return this; }
        public OaMenuBuilder menuType(Integer menuType) { this.menuType = menuType; return this; }
        public OaMenuBuilder status(Integer status) { this.status = status; return this; }
        public OaMenuBuilder target(String target) { this.target = target; return this; }
        public OaMenuBuilder routeName(String routeName) { this.routeName = routeName; return this; }
        public OaMenuBuilder cacheRoute(Boolean cacheRoute) { this.cacheRoute = cacheRoute; return this; }
        public OaMenuBuilder multiTab(Boolean multiTab) { this.multiTab = multiTab; return this; }
        public OaMenuBuilder i18nKey(String i18nKey) { this.i18nKey = i18nKey; return this; }
        public OaMenuBuilder verifyType(Integer verifyType) { this.verifyType = verifyType; return this; }
        public OaMenuBuilder verifyPassword(String verifyPassword) { this.verifyPassword = verifyPassword; return this; }
        public OaMenuBuilder contextMenuId(Long contextMenuId) { this.contextMenuId = contextMenuId; return this; }
        public OaMenuBuilder backgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; return this; }
        public OaMenuBuilder fontSize(String fontSize) { this.fontSize = fontSize; return this; }
        public OaMenuBuilder extData(String extData) { this.extData = extData; return this; }
        public OaMenuBuilder childIds(List<Long> childIds) { this.childIds = childIds; return this; }
        public OaMenuBuilder children(List<OaMenu> children) { this.children = children; return this; }
        public OaMenuBuilder createBy(String createBy) { this.createBy = createBy; return this; }
        public OaMenuBuilder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public OaMenuBuilder updateBy(String updateBy) { this.updateBy = updateBy; return this; }
        public OaMenuBuilder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }
        public OaMenuBuilder delFlag(Boolean delFlag) { this.delFlag = delFlag; return this; }
        public OaMenuBuilder remark(String remark) { this.remark = remark; return this; }
        public OaMenuBuilder create_time(String create_time) { this.create_time = create_time; return this; }
        public OaMenuBuilder update_time(String update_time) { this.update_time = update_time; return this; }
        public OaMenuBuilder version(Long version) { this.version = version; return this; }
        public OaMenuBuilder deleted(Boolean deleted) { this.deleted = deleted; return this; }

        public OaMenu build() {
            OaMenu menu = new OaMenu();
            menu.id = this.id;
            menu.menuTypeId = this.menuTypeId;
            menu.parentId = this.parentId;
            menu.parentIds = this.parentIds;
            menu.menuName = this.menuName;
            menu.path = this.path;
            menu.component = this.component;
            menu.href = this.href;
            menu.icon = this.icon;
            menu.isShow = this.isShow;
            menu.permission = this.permission;
            menu.sort = this.sort;
            menu.menuType = this.menuType;
            menu.status = this.status;
            menu.target = this.target;
            menu.routeName = this.routeName;
            menu.cacheRoute = this.cacheRoute;
            menu.multiTab = this.multiTab;
            menu.i18nKey = this.i18nKey;
            menu.verifyType = this.verifyType;
            menu.verifyPassword = this.verifyPassword;
            menu.contextMenuId = this.contextMenuId;
            menu.backgroundColor = this.backgroundColor;
            menu.fontSize = this.fontSize;
            menu.extData = this.extData;
            menu.childIds = this.childIds != null ? this.childIds : new ArrayList<>();
            menu.children = this.children != null ? this.children : new ArrayList<>();
            menu.createBy = this.createBy;
            menu.createTime = this.createTime;
            menu.updateBy = this.updateBy;
            menu.updateTime = this.updateTime;
            menu.delFlag = this.delFlag;
            menu.remark = this.remark;
            menu.version = this.version;
            menu.deleted = this.deleted;
            return menu;
        }
    }
}
