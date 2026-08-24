package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * CMS栏目持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_category")
public class FeCmsCategoryPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 父级ID */
    private Long parentId;

    /** 所有父级编号 */
    private String parentIds;

    /** 栏目编码 */
    private String categoryCode;

    /** 栏目模型 */
    private String module;

    /** 栏目类型 */
    private String categoryType;

    /** 名称 */
    private String categoryName;

    /** 图片/图标 */
    private String categoryIcon;

    /** 外部链接 */
    private String href;

    /** 链接目标 */
    private String target;

    /** 描述 */
    private String categoryDesc;

    /** 关键字 */
    private String keywords;

    /** 排序 */
    private Integer sortOrder;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 是否在导航显示 */
    private String inMenu;

    /** 是否在分类页显示 */
    private String inList;

    /** 展现方式 */
    private String showModes;

    /** 是否允许评论 */
    private String allowComment;

    /** 是否需要审核 */
    private String isAudit;

    /** 是否公开: 0-否 1-是 */
    private String isPublic;

    /** 权重 */
    private Integer weight;

    /** 自定义列表视图 */
    private String customListView;

    /** 自定义内容视图 */
    private String customContentView;

    /** 视图参数 */
    private String viewConfig;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    /** 子分类列表（非数据库字段） */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @TableField(exist = false)
    private List<FeCmsCategoryPO> children = new ArrayList<>();

    // === 兼容旧字段名（JDK 25 + Lombok 兼容） ===
    public String getName() { return categoryName; }
    public void setName(String name) { this.categoryName = name; }
    public String getImage() { return categoryIcon; }
    public void setImage(String image) { this.categoryIcon = image; }
    public String getDescription() { return categoryDesc; }
    public void setDescription(String description) { this.categoryDesc = description; }
    public Integer getSort() { return sortOrder; }
    public void setSort(Integer sort) { this.sortOrder = sort; }
}
