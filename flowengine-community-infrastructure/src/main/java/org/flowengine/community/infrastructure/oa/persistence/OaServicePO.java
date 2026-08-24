package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * OA服务PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_service")
@KeySequence("fe_oa_service_seq")
public class OaServicePO extends OaBasePO {

    @TableField("service_name")
    private String serviceName;

    @TableField("service_code")
    private String serviceCode;

    @TableField("service_no")
    private String serviceNo;

    @TableField("category_id")
    private String categoryId;

    @TableField("cover_url")
    private String coverUrl;

    @TableField("description")
    private String description;

    @TableField("content")
    private String content;

    @TableField("status")
    private String status;

    @TableField("view_count")
    private Integer viewCount;

    @TableField("use_count")
    private Integer useCount;

    @TableField("favorite_count")
    private Integer favoriteCount;

    // Controller 别名方法 - 基本信息
    public String getName() { return serviceName; }
    public void setName(String name) { this.serviceName = name; }
    public String getShortName() { return serviceName; }
    public void setShortName(String shortName) { this.serviceName = shortName; }
    public String getCategoryName() { return ""; }
    public void setCategoryName(String categoryName) { }
    public String getType() { return ""; }
    public void setType(String type) { }
    public String getLevel() { return ""; }
    public void setLevel(String level) { }
    public String getProvider() { return ""; }
    public void setProvider(String provider) { }

    // Controller 别名方法 - 联系信息
    private String contactUser;
    private String contactPhone;
    private String contactEmail;
    public String getContactUser() { return contactUser; }
    public void setContactUser(String contactUser) { this.contactUser = contactUser; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    // Controller 别名方法 - URL和图片
    private String serviceUrl;
    private String mobileUrl;
    private String iconUrl;
    private String logoUrl;
    private String screenshots;
    public String getServiceUrl() { return serviceUrl; }
    public void setServiceUrl(String serviceUrl) { this.serviceUrl = serviceUrl; }
    public String getMobileUrl() { return mobileUrl; }
    public void setMobileUrl(String mobileUrl) { this.mobileUrl = mobileUrl; }
    public String getIconUrl() { return iconUrl; }
    public void setIconUrl(String iconUrl) { this.iconUrl = iconUrl; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getScreenshots() { return screenshots; }
    public void setScreenshots(String screenshots) { this.screenshots = screenshots; }

    // Controller 别名方法 - 标签和价格
    private String tags;
    private BigDecimal price;
    private BigDecimal discountPrice;
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getDiscountPrice() { return discountPrice; }
    public void setDiscountPrice(BigDecimal discountPrice) { this.discountPrice = discountPrice; }

    // Controller 别名方法 - 状态标志
    private Integer freeTrialDays;
    private Integer isFree;
    private Integer isRecommend;
    private Integer isHot;
    private Integer isNew;
    private Integer sort;
    public Integer getFreeTrialDays() { return freeTrialDays; }
    public void setFreeTrialDays(Integer freeTrialDays) { this.freeTrialDays = freeTrialDays; }
    public Integer getIsFree() { return isFree; }
    public void setIsFree(Integer isFree) { this.isFree = isFree; }
    public Integer getIsRecommend() { return isRecommend; }
    public void setIsRecommend(Integer isRecommend) { this.isRecommend = isRecommend; }
    public Integer getIsHot() { return isHot; }
    public void setIsHot(Integer isHot) { this.isHot = isHot; }
    public Integer getIsNew() { return isNew; }
    public void setIsNew(Integer isNew) { this.isNew = isNew; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    // Controller 别名方法 - 版本和文档
    private String version;
    private String updateCycle;
    private String documentationUrl;
    private String demoUrl;
    private String apiDocsUrl;
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getUpdateCycle() { return updateCycle; }
    public void setUpdateCycle(String updateCycle) { this.updateCycle = updateCycle; }
    public String getDocumentationUrl() { return documentationUrl; }
    public void setDocumentationUrl(String documentationUrl) { this.documentationUrl = documentationUrl; }
    public String getDemoUrl() { return demoUrl; }
    public void setDemoUrl(String demoUrl) { this.demoUrl = demoUrl; }
    public String getApiDocsUrl() { return apiDocsUrl; }
    public void setApiDocsUrl(String apiDocsUrl) { this.apiDocsUrl = apiDocsUrl; }

    // Controller 别名方法 - 支持信息
    private Integer support24h;
    private String supportWay;
    private String serviceAgreement;
    private String privacyPolicy;
    private String slaAgreement;
    private String securityCert;
    private Integer apiCount;
    public Integer getSupport24h() { return support24h; }
    public void setSupport24h(Integer support24h) { this.support24h = support24h; }
    public String getSupportWay() { return supportWay; }
    public void setSupportWay(String supportWay) { this.supportWay = supportWay; }
    public String getServiceAgreement() { return serviceAgreement; }
    public void setServiceAgreement(String serviceAgreement) { this.serviceAgreement = serviceAgreement; }
    public String getPrivacyPolicy() { return privacyPolicy; }
    public void setPrivacyPolicy(String privacyPolicy) { this.privacyPolicy = privacyPolicy; }
    public String getSlaAgreement() { return slaAgreement; }
    public void setSlaAgreement(String slaAgreement) { this.slaAgreement = slaAgreement; }
    public String getSecurityCert() { return securityCert; }
    public void setSecurityCert(String securityCert) { this.securityCert = securityCert; }
    public Integer getApiCount() { return apiCount; }
    public void setApiCount(Integer apiCount) { this.apiCount = apiCount; }
}
