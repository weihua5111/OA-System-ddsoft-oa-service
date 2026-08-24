package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS站点持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_site")
public class FeCmsSitePO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点名称 */
    private String name;
    private String siteName;

    /** 站点标题 */
    private String title;
    private String siteTitle;

    /** Logo */
    private String logo;
    private String siteLogo;

    /** 描述 */
    private String description;
    private String siteDescription;

    /** 关键字 */
    private String keywords;
    private String siteKeywords;

    /** 主题 */
    private String theme;

    /** 版权信息 */
    private String copyright;

    /** 自定义首页视图 */
    private String customIndexView;

    /** 域名 */
    private String domain;
    private String siteDomain;

    /** 站点路径 */
    private String path;
    private String siteCode;

    /** 删除标记 */
    private String delFlag;

    /** 是否默认站点 */
    private String isDefault;

    /** 站点状态 */
    private String status;

    /** 租户编码 */
    private String tenantCode;
}
