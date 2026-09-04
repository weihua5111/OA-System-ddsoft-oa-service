package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程分类领域模型
 *
 * 开发时间：2026-09-04
 * 职责：流程分类的核心领域对象，映射 fe_wf_category 表的业务字段
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Category {

    /** 主键ID */
    private Long id;

    /** 分类业务ID（UUID字符串，唯一标识） */
    private String categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码 */
    private String categoryCode;

    /** 父分类ID */
    private String parentId;

    /** 分类类型: 1-流程分类 */
    private Integer categoryType;

    /** 排序 */
    private Integer sort;

    /** 分类图标 */
    private String icon;

    /** 分类颜色 */
    private String color;

    /** 状态: 0-禁用, 1-启用 */
    private Integer status;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
