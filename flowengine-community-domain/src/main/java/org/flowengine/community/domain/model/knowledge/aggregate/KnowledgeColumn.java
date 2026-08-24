package org.flowengine.community.domain.model.knowledge.aggregate;

import java.time.LocalDateTime;

/**
 * 知识栏目聚合根
 */
public class KnowledgeColumn {

    private Long id;
    private String parentId;
    private String moduleId;
    private String name;
    private Integer sort;
    private String managerAuth;
    private Integer backgroundType;
    private String backgroundColor;
    private String backgroundImage;
    private String description;
    private String logo;
    private String application;
    private String applicationName;
    private String title;
    private String fontSize;
    private String fontColor;
    private Integer visibility;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public KnowledgeColumn() {
    }

    public KnowledgeColumn(Long id) {
        this.id = id;
    }

    public boolean isPublic() {
        return visibility == null || visibility == 0;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getModuleId() { return moduleId; }
    public void setModuleId(String moduleId) { this.moduleId = moduleId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getManagerAuth() { return managerAuth; }
    public void setManagerAuth(String managerAuth) { this.managerAuth = managerAuth; }
    public Integer getBackgroundType() { return backgroundType; }
    public void setBackgroundType(Integer backgroundType) { this.backgroundType = backgroundType; }
    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
    public String getBackgroundImage() { return backgroundImage; }
    public void setBackgroundImage(String backgroundImage) { this.backgroundImage = backgroundImage; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLogo() { return logo; }
    public void setLogo(String logo) { this.logo = logo; }
    public String getApplication() { return application; }
    public void setApplication(String application) { this.application = application; }
    public String getApplicationName() { return applicationName; }
    public void setApplicationName(String applicationName) { this.applicationName = applicationName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getFontSize() { return fontSize; }
    public void setFontSize(String fontSize) { this.fontSize = fontSize; }
    public String getFontColor() { return fontColor; }
    public void setFontColor(String fontColor) { this.fontColor = fontColor; }
    public Integer getVisibility() { return visibility; }
    public void setVisibility(Integer visibility) { this.visibility = visibility; }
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
}
