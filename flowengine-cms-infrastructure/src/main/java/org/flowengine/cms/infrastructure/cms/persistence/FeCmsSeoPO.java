package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMSSEO配置持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_seo")
public class FeCmsSeoPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** SEO标题 */
    private String seoTitle;

    /** SEO关键字 */
    private String seoKeywords;

    /** SEO描述 */
    private String seoDescription;

    /** 页面类型: index-首页 category-栏目 article-文章 */
    private String pageType;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}