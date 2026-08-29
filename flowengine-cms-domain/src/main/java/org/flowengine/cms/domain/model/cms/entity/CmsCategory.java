package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * 栏目聚合根实体（树形结构）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsCategory extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsCategory() {
    }

    public CmsCategory(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 归属站点ID */
    private Long siteId;

    /** 父级ID */
    private Long parentId;

    /** 所有父级编号 */
    private String parentIds;

    /** 栏目模型 */
    private String module;

    /** 栏目名称 */
    private String name;

    /** 栏目图片 */
    private String image;

    /** 外部链接 */
    private String href;

    /** 链接目标 */
    private String target;

    /** 描述 */
    private String description;

    /** 关键字 */
    private String keywords;

    /** 排序 */
    private Integer sort;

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

    /** 自定义列表视图 */
    private String customListView;

    /** 自定义内容视图 */
    private String customContentView;

    /** 视图参数 */
    private String viewConfig;

    /** 删除标记 */
    @TableLogic
    private String delFlag;

    /** 默认模板 */
    public static final String DEFAULT_TEMPLATE = "frontList";

    /** 是否为根栏目 */
    public boolean isRoot() {
        return getId() != null && getId().equals(1L);
    }

    /**
     * 获取层级深度
     */
    public int getDepth() {
        if (parentIds == null || parentIds.isBlank()) {
            return 1;
        }
        return parentIds.split(",").length + 1;
    }

    /**
     * 获取完整路径名称
     */
    public String getFullPath() {
        return parentIds + (parentIds != null && !parentIds.endsWith(",") ? "," : "") + getId();
    }
}