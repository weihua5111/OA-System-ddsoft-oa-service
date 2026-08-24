package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS域名持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_domain")
public class FeCmsDomainPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 域名 */
    private String domain;

    /** 是否默认 */
    private String isDefault;

    /** 域名类型: pc-电脑端 mobile-移动端 */
    private String domainType;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}