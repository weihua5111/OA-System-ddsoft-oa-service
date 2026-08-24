package org.flowengine.infrastructure.report.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 报表分类持久化对象
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("fe_report_category")
public class ReportCategoryPO {

    /**
     * 分类ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long categoryId;

    /**
     * 分类名称
     */
    private String categoryName;

    /**
     * 分类编码
     */
    private String categoryCode;

    /**
     * 父分类ID
     */
    private Long parentId;

    /**
     * 分类图标
     */
    private String icon;

    /**
     * 分类描述
     */
    private String description;

    /**
     * 排序号
     */
    private Integer sortOrder;

    /**
     * 分类层级
     */
    private Integer level;

    /**
     * 分类路径
     */
    private String treePath;

    /**
     * 是否叶子节点
     */
    private Boolean isLeaf;

    /**
     * 分类状态
     */
    private String status;

    /**
     * 分类下报表数量
     */
    private Integer reportCount;

    /**
     * 创建者ID
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者ID
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标记
     */
    @TableLogic
    private Boolean delFlag;

    /**
     * 租户ID
     */
    private Long tenantId;
}