package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;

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

    /** 20261212-chenweihua：批改分数区间守卫自阅卷服务收进实体——闭区间 [0, maxScore]，文案带满分逐字保留 */
    public static void requireScoreInRange(double score, double maxScore) {
        if (score < 0 || score > maxScore) {
            throw new ServiceException("分数必须在 0–" + maxScore + " 之间");
        }
    }
}
