package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS轮播图持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_carousel")
public class FeCmsCarouselPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 轮播图标题 */
    private String title;

    /** 图片URL */
    private String imageUrl;

    /** 链接地址 */
    private String linkUrl;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort;

    /** 是否新窗口打开 */
    private String isBlank;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}