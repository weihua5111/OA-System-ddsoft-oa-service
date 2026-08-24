package org.flowengine.wiki.infrastructure.wiki.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 词条分类持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_wiki_category")
public class WikiCategoryPO extends WikiBaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码 */
    private String categoryCode;

    /** 分类图标 */
    private String icon;

    /** 父级ID */
    private Long parentId;

    /** 排序 */
    private Integer sort;

    /** 分类描述 */
    private String description;

    /** 词条数量 */
    private Integer entryCount;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 删除标记 */
    private String delFlag;
}
