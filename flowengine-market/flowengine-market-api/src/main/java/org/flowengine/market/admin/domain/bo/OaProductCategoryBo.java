package org.flowengine.market.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 产品分类 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductCategoryBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 分类名称 */
    private String categoryName;

    /** 父级ID */
    private String parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 显示顺序 */
    private Integer orderNum;

    /** 分类图标 */
    private String icon;

    /** 分类简介 */
    private String description;

    /** 状态: 0-正常 1-停用 */
    private Integer status;

    /** 分类类型: 1-产品分类 */
    private String categoryType;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remarks;
}
