package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskReport;

/**
 * 任务汇报持久化实体（collab_task_report，B-P1-05）
 *
 * <p>reportType：daily/week/stage/custom；reviewStatus：0=未批阅 1=已批阅。
 *
 * <p>：新增结构化汇报字段（完成了什么/是否完成/实际投入/问题/解决/支持/下一步）
 * 与三态评价字段，支撑「参与人汇报 + 负责人结项评价」全链路；
 * submitterName 反范式落库是为了列表页免联 sys_user（与 reviewerName 同口径）。
 *
 */
@Data
@TableName("collab_task_report")
public class CollabTaskReportPO implements CollabTaskReport, Serializable {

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

    /** 汇报归属 MEMBER=参与人汇报 OWNER=负责人（结项）汇报，结项门槛按此维度统计未评价条数 */
    private String reportCategory;

    /** 本期完成的工作事项（纯文本要点） */
    private String workItems;

    /** 是否完成任务 NULL=未表态 0=未完成 1=已完成 */
    private Integer finished;

    /** 未完成时的完成百分比 0-100 */
    private Integer finishProgress;

    /** 本期实际投入工时（小时） */
    private Integer actualHours;

    /** 遇到的问题 */
    private String problems;

    /** 如何解决 */
    private String solutions;

    /** 需要的支持 */
    private String supports;

    /** 下一步工作 */
    private String nextPlan;

    /** 负责人评价 NULL=未评价 1=认可 0=不认可（结项前必须非 NULL） */
    private Integer reviewApproved;

    /** 汇报人姓名（反范式，列表免联表） */
    private String submitterName;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}