package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务汇报持久化实体（collab_task_report，B-P1-05）
 *
 * <p>reportType：daily/week/stage/custom；reviewStatus：0=未批阅 1=已批阅。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_report")
public class CollabTaskReportPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** 汇报类型 daily/week/stage/custom */
    private String reportType;

    /** 汇报内容 */
    private String content;

    /** 汇报归属日期(YYYY-MM-DD 或 YYYY-Www) */
    private String workDate;

    /** 批阅状态 0未批阅 1已批阅 */
    private Integer reviewStatus;

    /** 批阅意见 */
    private String reviewComment;

    private Long reviewerId;

    private String reviewerName;

    private LocalDateTime reviewTime;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}