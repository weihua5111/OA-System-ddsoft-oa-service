package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 知识栏目 PO - 对应表 knowledge_column
 */
@EqualsAndHashCode(callSuper = true)
@TableName("knowledge_column")
public class KnowledgeColumnPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 上级栏目ID
     */
    @TableField("parent_id")
    private String parentId;

    /**
     * 模块ID
     */
    @TableField("module_id")
    private String moduleId;

    /**
     * 栏目名称
     */
    @TableField("name")
    private String name;

    /**
     * 排序号
     */
    @TableField("sort")
    private Integer sort;

    /**
     * 管理权限 (1可加精2可置顶3删除评论4置顶评论)
     */
    @TableField("manager_auth")
    private String managerAuth;

    /**
     * 背景类型（1：背景色 2：背景图）
     */
    @TableField("background_type")
    private Integer backgroundType;

    /**
     * 背景色
     */
    @TableField("background_color")
    private String backgroundColor;

    /**
     * 背景图
     */
    @TableField("background_image")
    private String backgroundImage;

    /**
     * 简介
     */
    @TableField("description")
    private String description;

    /**
     * Logo图标
     */
    @TableField("logo")
    private String logo;

    /**
     * 应用标识
     */
    @TableField("application")
    private String application;

    /**
     * 应用名称
     */
    @TableField("application_name")
    private String applicationName;

    /**
     * 标题
     */
    @TableField("title")
    private String title;

    /**
     * 字体大小
     */
    @TableField("font_size")
    private String fontSize;

    /**
     * 字体颜色
     */
    @TableField("font_color")
    private String fontColor;

    /**
     * 可见性 (0-公开 1-私有 2-指定用户)
     */
    @TableField("visibility")
    private Integer visibility;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getModuleId() {
        return moduleId;
    }

    public void setModuleId(String moduleId) {
        this.moduleId = moduleId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public String getManagerAuth() {
        return managerAuth;
    }

    public void setManagerAuth(String managerAuth) {
        this.managerAuth = managerAuth;
    }

    public Integer getBackgroundType() {
        return backgroundType;
    }

    public void setBackgroundType(Integer backgroundType) {
        this.backgroundType = backgroundType;
    }

    public String getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(String backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public String getBackgroundImage() {
        return backgroundImage;
    }

    public void setBackgroundImage(String backgroundImage) {
        this.backgroundImage = backgroundImage;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLogo() {
        return logo;
    }

    public void setLogo(String logo) {
        this.logo = logo;
    }

    public String getApplication() {
        return application;
    }

    public void setApplication(String application) {
        this.application = application;
    }

    public String getApplicationName() {
        return applicationName;
    }

    public void setApplicationName(String applicationName) {
        this.applicationName = applicationName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFontSize() {
        return fontSize;
    }

    public void setFontSize(String fontSize) {
        this.fontSize = fontSize;
    }

    public String getFontColor() {
        return fontColor;
    }

    public void setFontColor(String fontColor) {
        this.fontColor = fontColor;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }

    public Integer getVisibility() {
        return visibility;
    }

    public void setVisibility(Integer visibility) {
        this.visibility = visibility;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }

    public String getTenantCode() {
        return tenantCode;
    }

    public void setTenantCode(String tenantCode) {
        this.tenantCode = tenantCode;
    }
}
