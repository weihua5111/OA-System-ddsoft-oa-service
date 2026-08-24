package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS合作伙伴持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_partner")
public class FeCmsPartnerPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 合作商名称 */
    private String name;

    /** Logo */
    private String logo;

    /** 合作类型 */
    private String partnerType;

    /** 网址 */
    private String website;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}