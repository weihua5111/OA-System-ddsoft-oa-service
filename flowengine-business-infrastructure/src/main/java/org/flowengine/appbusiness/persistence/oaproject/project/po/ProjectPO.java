package org.flowengine.appbusiness.persistence.oaproject.project.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA项目实体
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_oa_project")
public class ProjectPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 创建部门
     */
    private Long createDept;

    /**
     * 创建者
     */
    private Long createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private Long updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常，1-删除）
     */
    private String delFlag;

    /**
     * 项目编号
     */
    private String projectNo;

    /**
     * 项目名称
     */
    private String projectName;

    /**
     * 项目描述
     */
    private String projectDesc;

    /**
     * 项目颜色
     */
    private String color;

    /**
     * 状态(0未开始/1进行中/2超时/3已完成/4已暂停)
     */
    private String status;

    /**
     * 优先级(0低/1中/2高)
     */
    private String priority;

    /**
     * 项目经理ID
     */
    private Long managerId;

    /**
     * 开始日期
     */
    private LocalDateTime startDate;

    /**
     * 结束日期
     */
    private LocalDateTime endDate;

    /**
     * 完成日期
     */
    private LocalDateTime finishDate;

    /**
     * 完成进度(0-100)
     */
    private Integer progress;

    /**
     * 图标
     */
    private String icon;

    /**
     * 封面图
     */
    private String coverImage;

    /**
     * 预算金额
     */
    private BigDecimal budget;

    /**
     * 实际成本
     */
    private BigDecimal actualCost;

    /**
     * 归档状态(0未归档/1已归档)
     */
    private String archiveFlag;

    /**
     * 父项目ID(0为顶级项目)
     */
    private Long parentId;

    /**
     * 是否为子项目(0否/1是)
     */
    private String isSubProject;

    /**
     * 星标等级(0-5)
     */
    private Integer starLevel;

    /**
     * 可见范围(JSON格式)
     */
    private String visibleRange;

    /**
     * 备注
     */
    private String remark;

    /**
     * 模板ID
     */
    private Long templateId;
}
