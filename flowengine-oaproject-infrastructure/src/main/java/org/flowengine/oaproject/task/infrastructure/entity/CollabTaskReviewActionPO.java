package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskReviewAction;

/**
 * 汇报批阅整改动作持久化实体（collab_task_review_action，B-P1-05）
 *
 * <p>上级批阅提出的整改要求一键转为检查项或子任务，并记录映射关系闭环留痕。
 *
 */
@Data
@TableName("collab_task_review_action")
public class CollabTaskReviewActionPO implements CollabTaskReviewAction, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long reportId;

    /** 汇报所属任务ID */
    private Long taskId;

    /** 动作类型 checklist/subtask */
    private String actionType;

    /** 生成的检查项/子任务ID */
    private Long targetId;

    /** 整改要求 */
    private String content;

    private Long createBy;

    private LocalDateTime createTime;
}