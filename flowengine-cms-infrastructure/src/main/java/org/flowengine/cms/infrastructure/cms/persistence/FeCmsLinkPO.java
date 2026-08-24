package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS链接持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_link")
public class FeCmsLinkPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 链接类型 */
    private String linkType;

    /** 链接名称 */
    private String name;
    private String linkName;

    /** 链接标题 */
    private String linkTitle;

    /** 链接地址 */
    private String url;
    private String linkUrl;

    /** Logo */
    private String logo;
    private String linkLogo;

    /** 描述 */
    private String description;
    private String linkDescription;

    /** 标题颜色 */
    private String color;

    /** 排序 */
    private Integer sort;
    private Integer sortOrder;

    /** 权重 */
    private Integer weight;

    /** 权重过期时间 */
    private String weightDate;

    /** 是否新窗口打开 */
    private String isBlank;

    /** 审核状态 */
    private String auditStatus;

    /** 是否发布 */
    private String isPublished;

    /** 浏览次数 */
    private Integer viewCount;

    /** 目标 */
    private String target;

    /** 备注 */
    private String remarks;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    // === 兼容旧字段名 ===
    public String getHref() { return url; }
    public void setHref(String href) { this.url = href; }
}