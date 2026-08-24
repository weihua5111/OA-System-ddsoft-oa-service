package org.flowengine.community.web.oa.po;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OA平台 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaPlatformPO {

    private Long id;
    private String name;
    private String shortName;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String type;
    private String level;
    private String domain;
    private String internalDomain;
    private String externalDomain;
    private String icon;
    private String iconUrl;
    private String logoUrl;
    private List<String> screenshots;
    private String url;
    private String provider;
    private Long ownerDeptId;
    private String ownerDeptName;
    private Long ownerUserId;
    private String ownerUserName;
    private String contactUser;
    private String contactPhone;
    private String contactEmail;
    private String techStack;
    private String deployMode;
    private String envType;
    private String accessType;
    private String authType;
    private Integer isFree;
    private BigDecimal price;
    private Integer isRecommend;
    private Integer isHot;
    private Integer sort;
    private String version;
    private String uptimeRate;
    private String documentationUrl;
    private String apiDocsUrl;
    private String remark;
    private Integer status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}