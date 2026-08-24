package org.flowengine.community.web.oa;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OA服务 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaServicePO {

    private Long id;
    private String name;
    private String shortName;
    private String categoryId;
    private String categoryName;
    private String type;
    private String level;
    private String provider;
    private String contactUser;
    private String contactPhone;
    private String contactEmail;
    private String description;
    private String serviceUrl;
    private String mobileUrl;
    private String iconUrl;
    private String logoUrl;
    private List<String> screenshots;
    private List<String> tags;
    private BigDecimal price;
    private BigDecimal discountPrice;
    private Integer freeTrialDays;
    private Boolean isFree;
    private Boolean isRecommend;
    private Boolean isHot;
    private Boolean isNew;
    private Integer sort;
    private String version;
    private String updateCycle;
    private String documentationUrl;
    private String demoUrl;
    private String apiDocsUrl;
    private Boolean support24h;
    private String supportWay;
    private String serviceAgreement;
    private String privacyPolicy;
    private String slaAgreement;
    private String securityCert;
    private Integer apiCount;
    private String remark;
    private Integer status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
