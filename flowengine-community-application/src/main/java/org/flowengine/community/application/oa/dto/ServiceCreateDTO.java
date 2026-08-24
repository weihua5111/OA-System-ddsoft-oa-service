package org.flowengine.community.application.oa.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 服务管理创建/更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class ServiceCreateDTO {

    /** 服务ID(更新时使用) */
    private String id;

    /** 服务名称 */
    private String name;

    /** 服务简称 */
    private String shortName;

    /** 服务分类ID */
    private String categoryId;

    /** 服务分类名称 */
    private String categoryName;

    /** 服务类型: self_build-自建, third_party-第三方, template-模板 */
    private String type;

    /** 状态: 0禁用, 1启用, 2待审核 */
    private Integer status;

    /** 服务等级: normal-普通, vip-VIP, core-核心 */
    private String level;

    /** 服务提供方 */
    private String provider;

    /** 联系人 */
    private String contactUser;

    /** 联系电话 */
    private String contactPhone;

    /** 联系邮箱 */
    private String contactEmail;

    /** 服务描述 */
    private String description;

    /** 服务地址(PC) */
    private String serviceUrl;

    /** 服务地址(移动端) */
    private String mobileUrl;

    /** 服务图标 */
    private String iconUrl;

    /** 服务LOGO */
    private String logoUrl;

    /** 截图(JSON数组) */
    private String screenshots;

    /** 标签(JSON数组) */
    private String tags;

    /** 价格(元/年) */
    private BigDecimal price;

    /** 优惠价格 */
    private BigDecimal discountPrice;

    /** 免费试用天数 */
    private Integer freeTrialDays;

    /** 是否免费: 0否, 1是 */
    private Integer isFree;

    /** 是否推荐: 0否, 1是 */
    private Integer isRecommend;

    /** 是否热门: 0否, 1是 */
    private Integer isHot;

    /** 是否新品: 0否, 1是 */
    private Integer isNew;

    /** 排序 */
    private Integer sort;

    /** 版本号 */
    private String version;

    /** 更新周期: daily-每日, weekly-每周, monthly-每月, quarterly-每季度 */
    private String updateCycle;

    /** 文档地址 */
    private String documentationUrl;

    /** 演示地址 */
    private String demoUrl;

    /** API文档地址 */
    private String apiDocsUrl;

    /** 是否7x24支持: 0否, 1是 */
    private Integer support24h;

    /** 支持方式: online-在线, phone-电话, email-邮件 */
    private String supportWay;

    /** 服务协议 */
    private String serviceAgreement;

    /** 隐私政策 */
    private String privacyPolicy;

    /** SLA协议 */
    private String slaAgreement;

    /** 安全认证 */
    private String securityCert;

    /** API调用次数限制(次/天) */
    private Integer apiCount;

    /** 备注 */
    private String remark;

    public ServiceCreateDTO() {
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

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getServiceUrl() {
        return serviceUrl;
    }

    public void setServiceUrl(String serviceUrl) {
        this.serviceUrl = serviceUrl;
    }

    public String getMobileUrl() {
        return mobileUrl;
    }

    public void setMobileUrl(String mobileUrl) {
        this.mobileUrl = mobileUrl;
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

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public BigDecimal getDiscountPrice() {
        return discountPrice;
    }

    public void setDiscountPrice(BigDecimal discountPrice) {
        this.discountPrice = discountPrice;
    }

    public Integer getFreeTrialDays() {
        return freeTrialDays;
    }

    public void setFreeTrialDays(Integer freeTrialDays) {
        this.freeTrialDays = freeTrialDays;
    }

    public Integer getIsFree() {
        return isFree;
    }

    public void setIsFree(Integer isFree) {
        this.isFree = isFree;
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

    public Integer getIsNew() {
        return isNew;
    }

    public void setIsNew(Integer isNew) {
        this.isNew = isNew;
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

    public String getUpdateCycle() {
        return updateCycle;
    }

    public void setUpdateCycle(String updateCycle) {
        this.updateCycle = updateCycle;
    }

    public String getDocumentationUrl() {
        return documentationUrl;
    }

    public void setDocumentationUrl(String documentationUrl) {
        this.documentationUrl = documentationUrl;
    }

    public String getDemoUrl() {
        return demoUrl;
    }

    public void setDemoUrl(String demoUrl) {
        this.demoUrl = demoUrl;
    }

    public String getApiDocsUrl() {
        return apiDocsUrl;
    }

    public void setApiDocsUrl(String apiDocsUrl) {
        this.apiDocsUrl = apiDocsUrl;
    }

    public Integer getSupport24h() {
        return support24h;
    }

    public void setSupport24h(Integer support24h) {
        this.support24h = support24h;
    }

    public String getSupportWay() {
        return supportWay;
    }

    public void setSupportWay(String supportWay) {
        this.supportWay = supportWay;
    }

    public String getServiceAgreement() {
        return serviceAgreement;
    }

    public void setServiceAgreement(String serviceAgreement) {
        this.serviceAgreement = serviceAgreement;
    }

    public String getPrivacyPolicy() {
        return privacyPolicy;
    }

    public void setPrivacyPolicy(String privacyPolicy) {
        this.privacyPolicy = privacyPolicy;
    }

    public String getSlaAgreement() {
        return slaAgreement;
    }

    public void setSlaAgreement(String slaAgreement) {
        this.slaAgreement = slaAgreement;
    }

    public String getSecurityCert() {
        return securityCert;
    }

    public void setSecurityCert(String securityCert) {
        this.securityCert = securityCert;
    }

    public Integer getApiCount() {
        return apiCount;
    }

    public void setApiCount(Integer apiCount) {
        this.apiCount = apiCount;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
