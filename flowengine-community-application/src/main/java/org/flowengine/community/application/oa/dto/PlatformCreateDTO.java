package org.flowengine.community.application.oa.dto;

import java.math.BigDecimal;

/**
 * 平台管理创建/更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class PlatformCreateDTO {

    /** 平台ID(更新时使用) */
    private String id;

    /** 平台名称 */
    private String name;

    /** 平台简称 */
    private String shortName;

    /** 平台分类ID */
    private String categoryId;

    /** 平台分类名称 */
    private String categoryName;

    /** 平台类型: internal-内部平台, external-外部平台, mixed-混合型 */
    private String type;

    /** 状态: 0禁用, 1启用, 2待审核 */
    private Integer status;

    /** 平台等级: normal-普通, important-重要, critical-关键 */
    private String level;

    /** 域名 */
    private String domain;

    /** 内网域名 */
    private String internalDomain;

    /** 外网域名 */
    private String externalDomain;

    /** 平台描述 */
    private String description;

    /** 平台图标 */
    private String iconUrl;

    /** 平台LOGO */
    private String logoUrl;

    /** 截图(JSON数组) */
    private String screenshots;

    /** 提供方 */
    private String provider;

    /** 归属部门ID */
    private String ownerDeptId;

    /** 归属部门名称 */
    private String ownerDeptName;

    /** 负责人ID */
    private String ownerUserId;

    /** 负责人名称 */
    private String ownerUserName;

    /** 联系人 */
    private String contactUser;

    /** 联系电话 */
    private String contactPhone;

    /** 联系邮箱 */
    private String contactEmail;

    /** 技术栈 */
    private String techStack;

    /** 部署方式: cloud-云部署, on-premise-本地部署, hybrid-混合部署 */
    private String deployMode;

    /** 环境类型: production-生产, staging-预发布, test-测试, dev-开发 */
    private String envType;

    /** 访问方式: browser-浏览器, app-APP, api-API, client-客户端 */
    private String accessType;

    /** 认证方式: sso-单点登录, oauth-OAuth, api_key-APIKey, basic-BasicAuth */
    private String authType;

    /** 是否免费: 0否, 1是 */
    private Integer isFree;

    /** 价格(元/年) */
    private BigDecimal price;

    /** 是否推荐: 0否, 1是 */
    private Integer isRecommend;

    /** 是否热门: 0否, 1是 */
    private Integer isHot;

    /** 排序 */
    private Integer sort;

    /** 版本号 */
    private String version;

    /** 可用率(%) */
    private BigDecimal uptimeRate;

    /** 文档地址 */
    private String documentationUrl;

    /** API文档地址 */
    private String apiDocsUrl;

    /** 备注 */
    private String remark;

    public PlatformCreateDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getShortName() {
        return shortName;
    }

    public void setShortName(String shortName) {
        this.shortName = shortName;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }

    public String getInternalDomain() {
        return internalDomain;
    }

    public void setInternalDomain(String internalDomain) {
        this.internalDomain = internalDomain;
    }

    public String getExternalDomain() {
        return externalDomain;
    }

    public void setExternalDomain(String externalDomain) {
        this.externalDomain = externalDomain;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getIconUrl() {
        return iconUrl;
    }

    public void setIconUrl(String iconUrl) {
        this.iconUrl = iconUrl;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }

    public String getScreenshots() {
        return screenshots;
    }

    public void setScreenshots(String screenshots) {
        this.screenshots = screenshots;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getOwnerDeptId() {
        return ownerDeptId;
    }

    public void setOwnerDeptId(String ownerDeptId) {
        this.ownerDeptId = ownerDeptId;
    }

    public String getOwnerDeptName() {
        return ownerDeptName;
    }

    public void setOwnerDeptName(String ownerDeptName) {
        this.ownerDeptName = ownerDeptName;
    }

    public String getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(String ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public String getOwnerUserName() {
        return ownerUserName;
    }

    public void setOwnerUserName(String ownerUserName) {
        this.ownerUserName = ownerUserName;
    }

    public String getContactUser() {
        return contactUser;
    }

    public void setContactUser(String contactUser) {
        this.contactUser = contactUser;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getTechStack() {
        return techStack;
    }

    public void setTechStack(String techStack) {
        this.techStack = techStack;
    }

    public String getDeployMode() {
        return deployMode;
    }

    public void setDeployMode(String deployMode) {
        this.deployMode = deployMode;
    }

    public String getEnvType() {
        return envType;
    }

    public void setEnvType(String envType) {
        this.envType = envType;
    }

    public String getAccessType() {
        return accessType;
    }

    public void setAccessType(String accessType) {
        this.accessType = accessType;
    }

    public String getAuthType() {
        return authType;
    }

    public void setAuthType(String authType) {
        this.authType = authType;
    }

    public Integer getIsFree() {
        return isFree;
    }

    public void setIsFree(Integer isFree) {
        this.isFree = isFree;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getIsRecommend() {
        return isRecommend;
    }

    public void setIsRecommend(Integer isRecommend) {
        this.isRecommend = isRecommend;
    }

    public Integer getIsHot() {
        return isHot;
    }

    public void setIsHot(Integer isHot) {
        this.isHot = isHot;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public BigDecimal getUptimeRate() {
        return uptimeRate;
    }

    public void setUptimeRate(BigDecimal uptimeRate) {
        this.uptimeRate = uptimeRate;
    }

    public String getDocumentationUrl() {
        return documentationUrl;
    }

    public void setDocumentationUrl(String documentationUrl) {
        this.documentationUrl = documentationUrl;
    }

    public String getApiDocsUrl() {
        return apiDocsUrl;
    }

    public void setApiDocsUrl(String apiDocsUrl) {
        this.apiDocsUrl = apiDocsUrl;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
