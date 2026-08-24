package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 产品分类 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductCategoryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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

    /** 分类类型: 1-产品分类 */
    private String categoryType;

    /** 状态: 0-正常 1-停用 */
    private Integer status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 子分类列表 */
    private List<OaProductCategoryVo> children;

    /** 获取排序值（兼容前端） */
    public Integer getSort() {
        return orderNum;
    }

    /** 设置排序值（兼容前端） */
    public void setSort(Integer sort) {
        this.orderNum = sort;
    }
}
