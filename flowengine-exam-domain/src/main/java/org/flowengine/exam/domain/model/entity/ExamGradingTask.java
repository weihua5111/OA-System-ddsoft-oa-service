package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_grading_task 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_grading_task")
public class ExamGradingTask extends ExamBaseEntity {

    /** 考试ID */
    private Long examId;

    /** 会话ID */
    private Long sessionId;

    /** 题目ID */
    private Long questionId;

    /** 考生ID */
    private Long candidateId;

    /** 批改状态 */
    private String status;
}
