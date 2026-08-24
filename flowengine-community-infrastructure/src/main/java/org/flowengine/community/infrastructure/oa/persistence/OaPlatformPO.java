package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA平台PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_platform")
@KeySequence("fe_oa_platform_seq")
public class OaPlatformPO extends OaBasePO {

    @TableField("platform_name")
    private String platformName;

    @TableField("platform_code")
    private String platformCode;

    @TableField("platform_no")
    private String platformNo;

    @TableField("cover_url")
    private String coverUrl;

    @TableField("description")
    private String description;

    @TableField("content")
    private String content;

    @TableField("status")
    private String status;

    // Controller 别名方法 - 基本信息
    public String getName() { return platformName; }
    public void setName(String name) { this.platformName = name; }
    public String getShortName() { return platformName; }
    public void setShortName(String shortName) { this.platformName = shortName; }

    // Controller 别名方法 - 分类信息
    private String categoryId;
    private String categoryName;
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    // Controller 别名方法 - 类型和级别
    private String type;
    private String level;
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    // Controller 别名方法 - 域名
    private String domain;
    private String internalDomain;
    private String externalDomain;
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain; }
    public String getInternalDomain() { return internalDomain; }
    public void setInternalDomain(String internalDomain) { this.internalDomain = internalDomain; }
    public String getExternalDomain() { return externalDomain; }
    public void setExternalDomain(String externalDomain) { this.externalDomain = externalDomain; }

    // Controller 别名方法 - 图片
    private String iconUrl;
    private String logoUrl;
    private String screenshots;
    public String getIconUrl() { return iconUrl; }
    public void setIconUrl(String iconUrl) { this.iconUrl = iconUrl; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getScreenshots() { return screenshots; }
    public void setScreenshots(String screenshots) { this.screenshots = screenshots; }

    // Controller 别名方法 - 供应商
    private String provider;
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    // Controller 别名方法 - 负责人信息
    private String ownerDeptId;
    private String ownerDeptName;
    private String ownerUserId;
    private String ownerUserName;
    private String contactUser;
    private String contactPhone;
    private String contactEmail;
    public String getOwnerDeptId() { return ownerDeptId; }
    public void setOwnerDeptId(String ownerDeptId) { this.ownerDeptId = ownerDeptId; }
    public String getOwnerDeptName() { return ownerDeptName; }
    public void setOwnerDeptName(String ownerDeptName) { this.ownerDeptName = ownerDeptName; }
    public String getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(String ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getOwnerUserName() { return ownerUserName; }
    public void setOwnerUserName(String ownerUserName) { this.ownerUserName = ownerUserName; }
    public String getContactUser() { return contactUser; }
    public void setContactUser(String contactUser) { this.contactUser = contactUser; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    // Controller 别名方法 - 技术信息
    private String techStack;
    private String deployMode;
    private String envType;
    private String accessType;
    private String authType;
    public String getTechStack() { return techStack; }
    public void setTechStack(String techStack) { this.techStack = techStack; }
    public String getDeployMode() { return deployMode; }
    public void setDeployMode(String deployMode) { this.deployMode = deployMode; }
    public String getEnvType() { return envType; }
    public void setEnvType(String envType) { this.envType = envType; }
    public String getAccessType() { return accessType; }
    public void setAccessType(String accessType) { this.accessType = accessType; }
    public String getAuthType() { return authType; }
    public void setAuthType(String authType) { this.authType = authType; }

    // Controller 别名方法 - 价格和状态
    private Integer isFree;
    private BigDecimal price;
    private Integer isRecommend;
    private Integer isHot;
    private Integer sort;
    public Integer getIsFree() { return isFree; }
    public void setIsFree(Integer isFree) { this.isFree = isFree; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Integer getIsRecommend() { return isRecommend; }
    public void setIsRecommend(Integer isRecommend) { this.isRecommend = isRecommend; }
    public Integer getIsHot() { return isHot; }
    public void setIsHot(Integer isHot) { this.isHot = isHot; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    // Controller 别名方法 - 版本信息
    private String version;
    private BigDecimal uptimeRate;
    private String documentationUrl;
    private String apiDocsUrl;
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public BigDecimal getUptimeRate() { return uptimeRate; }
    public void setUptimeRate(BigDecimal uptimeRate) { this.uptimeRate = uptimeRate; }
    public String getDocumentationUrl() { return documentationUrl; }
    public void setDocumentationUrl(String documentationUrl) { this.documentationUrl = documentationUrl; }
    public String getApiDocsUrl() { return apiDocsUrl; }
    public void setApiDocsUrl(String apiDocsUrl) { this.apiDocsUrl = apiDocsUrl; }
}
