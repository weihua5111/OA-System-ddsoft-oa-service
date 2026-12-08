package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskWorklog;

/**
 * 任务工时填报持久化实体（collab_task_worklog，B-P1-04）
 *
 * <p>status：0=待审批 1=已通过 2=已驳回；abnormalFlag 单日超标准预警 0正常/1异常。
 *
 */
@Data
@TableName("collab_task_worklog")
public class CollabTaskWorklogPO implements CollabTaskWorklog, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** 工时日期 */
    private LocalDate workDate;

    /** 填报工时(小时) */
    private Integer hours;

    /** 工作内容说明 */
    private String content;

    /** 审批状态 0待审批 1已通过 2已驳回 */
    private Integer status;

    /** 单日超标准预警 0正常 1异常 */
    private Integer abnormalFlag;

    private Long auditUserId;

    private String auditUserName;

    private String auditComment;

    private LocalDateTime auditTime;

    private Long createBy;

    private LocalDateTime createTime;
}