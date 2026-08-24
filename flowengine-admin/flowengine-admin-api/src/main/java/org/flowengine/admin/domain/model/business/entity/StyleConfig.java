package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 样式配置实体（用户统一的肤/新建流程样式/工作应用样式/菜单折叠样式）
 * 参照若依 CSSSetting 实现
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_style_config")
public class StyleConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置类型 ====================
    /** 配置类型：skin-用户统一的肤，flow-新建流程样式，work-工作应用样式，menu-菜单折叠样式 */
    private String configType;

    /** 配置名称 */
    private String configName;

    /** 是否启用：0-禁用 1-启用 */
    private String enabled;

    // ==================== 用户统一肤配置 ====================
    /** 菜单样式/主题 */
    private String menuCss;

    /** PC端应用样式 */
    private String applicationStytlePc;

    /** 移动端应用样式 */
    private String applicationStytleMobile;

    // ==================== 新建流程样式配置 ====================
    /** 流程详情宽度 */
    private Integer flowWith;

    /** 流程详情页面整体宽度 */
    private Integer indexWith;

    /** 流程头宽度 */
    private Integer headWith;

    /** 表单宽度 */
    private Integer formWith;

    /** 公共附件宽度 */
    private Integer publicFileWith;

    /** 意见宽度 */
    private Integer opinionWith;

    // ==================== 工作应用样式配置 ====================
    /** 工作应用样式 */
    private String workCss;

    /** 工作应用图标大小 */
    private Integer workIconSize;

    /** 工作应用列数 */
    private Integer workColumnCount;

    // ==================== 菜单折叠样式配置 ====================
    /** 菜单折叠样式 */
    private String menuCollapseCss;

    /** 菜单折叠宽度 */
    private Integer menuCollapseWidth;

    /** 菜单展开宽度 */
    private Integer menuExpandWidth;

    /** 菜单折叠动画时长(ms) */
    private Integer menuAnimationDuration;

    // ==================== 肤色配置 ====================
    /** 肤色ID */
    private Long skinId;

    /** 肤色名称 */
    private String skinName;

    /** 头部背景颜色1 */
    private String headerBgColor1;

    /** 头部背景颜色2 */
    private String headerBgColor2;

    /** 头部菜单一级背景色 */
    private String headerMenuOneBgColor;

    /** 侧边背景颜色 */
    private String siderBgColor;

    /** 侧边菜单一级背景色 */
    private String siderMenuOneBgColor;

    /** Logo背景颜色 */
    private String logoBgColor;

    /** Logo文字颜色 */
    private String logoTextColor;

    /** 主色调 */
    private String primaryColor;

    // ==================== 权限配置 ====================
    /** 关联用户ID(JSON数组) */
    private String userIds;

    /** 关联部门ID(JSON数组) */
    private String deptIds;

    /** 关联角色ID(JSON数组) */
    private String roleIds;

    // ==================== 通用字段 ====================
    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // 显式 getter/setter 方法（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getConfigType() { return configType; }
    public void setConfigType(String configType) { this.configType = configType; }
    public String getConfigName() { return configName; }
    public void setConfigName(String configName) { this.configName = configName; }
    public String getEnabled() { return enabled; }
    public void setEnabled(String enabled) { this.enabled = enabled; }
    public String getMenuCss() { return menuCss; }
    public void setMenuCss(String menuCss) { this.menuCss = menuCss; }
    public String getApplicationStytlePc() { return applicationStytlePc; }
    public void setApplicationStytlePc(String applicationStytlePc) { this.applicationStytlePc = applicationStytlePc; }
    public String getApplicationStytleMobile() { return applicationStytleMobile; }
    public void setApplicationStytleMobile(String applicationStytleMobile) { this.applicationStytleMobile = applicationStytleMobile; }
    public Integer getFlowWith() { return flowWith; }
    public void setFlowWith(Integer flowWith) { this.flowWith = flowWith; }
    public Integer getIndexWith() { return indexWith; }
    public void setIndexWith(Integer indexWith) { this.indexWith = indexWith; }
    public Integer getHeadWith() { return headWith; }
    public void setHeadWith(Integer headWith) { this.headWith = headWith; }
    public Integer getFormWith() { return formWith; }
    public void setFormWith(Integer formWith) { this.formWith = formWith; }
    public Integer getPublicFileWith() { return publicFileWith; }
    public void setPublicFileWith(Integer publicFileWith) { this.publicFileWith = publicFileWith; }
    public Integer getOpinionWith() { return opinionWith; }
    public void setOpinionWith(Integer opinionWith) { this.opinionWith = opinionWith; }
    public String getWorkCss() { return workCss; }
    public void setWorkCss(String workCss) { this.workCss = workCss; }
    public Integer getWorkIconSize() { return workIconSize; }
    public void setWorkIconSize(Integer workIconSize) { this.workIconSize = workIconSize; }
    public Integer getWorkColumnCount() { return workColumnCount; }
    public void setWorkColumnCount(Integer workColumnCount) { this.workColumnCount = workColumnCount; }
    public String getMenuCollapseCss() { return menuCollapseCss; }
    public void setMenuCollapseCss(String menuCollapseCss) { this.menuCollapseCss = menuCollapseCss; }
    public Integer getMenuCollapseWidth() { return menuCollapseWidth; }
    public void setMenuCollapseWidth(Integer menuCollapseWidth) { this.menuCollapseWidth = menuCollapseWidth; }
    public Integer getMenuExpandWidth() { return menuExpandWidth; }
    public void setMenuExpandWidth(Integer menuExpandWidth) { this.menuExpandWidth = menuExpandWidth; }
    public Integer getMenuAnimationDuration() { return menuAnimationDuration; }
    public void setMenuAnimationDuration(Integer menuAnimationDuration) { this.menuAnimationDuration = menuAnimationDuration; }
    public Long getSkinId() { return skinId; }
    public void setSkinId(Long skinId) { this.skinId = skinId; }
    public String getSkinName() { return skinName; }
    public void setSkinName(String skinName) { this.skinName = skinName; }
    public String getHeaderBgColor1() { return headerBgColor1; }
    public void setHeaderBgColor1(String headerBgColor1) { this.headerBgColor1 = headerBgColor1; }
    public String getHeaderBgColor2() { return headerBgColor2; }
    public void setHeaderBgColor2(String headerBgColor2) { this.headerBgColor2 = headerBgColor2; }
    public String getHeaderMenuOneBgColor() { return headerMenuOneBgColor; }
    public void setHeaderMenuOneBgColor(String headerMenuOneBgColor) { this.headerMenuOneBgColor = headerMenuOneBgColor; }
    public String getSiderBgColor() { return siderBgColor; }
    public void setSiderBgColor(String siderBgColor) { this.siderBgColor = siderBgColor; }
    public String getSiderMenuOneBgColor() { return siderMenuOneBgColor; }
    public void setSiderMenuOneBgColor(String siderMenuOneBgColor) { this.siderMenuOneBgColor = siderMenuOneBgColor; }
    public String getLogoBgColor() { return logoBgColor; }
    public void setLogoBgColor(String logoBgColor) { this.logoBgColor = logoBgColor; }
    public String getLogoTextColor() { return logoTextColor; }
    public void setLogoTextColor(String logoTextColor) { this.logoTextColor = logoTextColor; }
    public String getPrimaryColor() { return primaryColor; }
    public void setPrimaryColor(String primaryColor) { this.primaryColor = primaryColor; }
    public String getUserIds() { return userIds; }
    public void setUserIds(String userIds) { this.userIds = userIds; }
    public String getDeptIds() { return deptIds; }
    public void setDeptIds(String deptIds) { this.deptIds = deptIds; }
    public String getRoleIds() { return roleIds; }
    public void setRoleIds(String roleIds) { this.roleIds = roleIds; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    // ==================== 常量定义 ====================
    public static final String CONFIG_TYPE_SKIN = "skin";
    public static final String CONFIG_TYPE_FLOW = "flow";
    public static final String CONFIG_TYPE_WORK = "work";
    public static final String CONFIG_TYPE_MENU = "menu";

    public static final String ENABLED = "1";
    public static final String ENABLED_TRUE = "1";
    public static final String DISABLED = "0";
}
