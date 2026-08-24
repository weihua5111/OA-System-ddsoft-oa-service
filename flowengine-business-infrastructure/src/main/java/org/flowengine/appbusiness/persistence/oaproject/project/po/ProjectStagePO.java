package org.flowengine.appbusiness.persistence.oaproject.project.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA项目阶段实体
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_oa_project_stage")
public class ProjectStagePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long createDept;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常，1-删除）
     */
    private String delFlag;

    /**
     * 项目ID
     */
    private Long projectId;

    /**
     * 阶段名称
     */
    private String stageName;

    /**
     * 阶段描述
     */
    private String stageDesc;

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
     * 排序号
     */
    private Integer sort;

    /**
     * 完成进度(0-100)
     */
    private Integer progress;

    /**
     * 状态(0未开始/1进行中/2已完成)
     */
    private String status;

    /**
     * 父阶段ID(0为顶级阶段)
     */
    private Long parentStageId;

    /**
     * 里程碑标记(0否/1是)
     */
    private String isMilestone;
}
