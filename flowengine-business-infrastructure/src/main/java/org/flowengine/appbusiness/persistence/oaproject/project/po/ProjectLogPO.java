package org.flowengine.appbusiness.persistence.oaproject.project.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA项目日志实体
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_oa_project_log")
public class ProjectLogPO implements Serializable {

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
     * 日志类型(1创建/2更新/3删除/4状态变更/5子项目)
     */
    private String logType;

    /**
     * 日志内容
     */
    private String content;

    /**
     * 操作人ID
     */
    private Long operateBy;

    /**
     * 操作时间
     */
    private LocalDateTime operateTime;

    /**
     * 关联ID(如任务ID)
     */
    private Long relatedId;

    /**
     * 关联类型(如TASK)
     */
    private String relatedType;
}
