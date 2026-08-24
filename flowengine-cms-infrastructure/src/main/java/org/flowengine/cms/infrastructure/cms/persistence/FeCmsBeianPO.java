package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS备案信息持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_beian")
public class FeCmsBeianPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 备案号 */
    private String beianNo;

    /** 备案链接 */
    private String beianUrl;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}