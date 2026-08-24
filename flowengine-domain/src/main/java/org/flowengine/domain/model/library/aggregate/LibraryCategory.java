package org.flowengine.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库分类实体
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class LibraryCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 父分类ID */
    private String parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码 */
    private String categoryCode;

    /** 分类类型: library-知识库 ebook-电子书 */
    private String categoryType;

    /** 排序 */
    private Integer sort;

    /** 图标 */
    private String icon;

    /** 颜色 */
    private String color;

    /** 描述 */
    private String description;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 备注 */
    private String remark;
}
