package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_exam 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_exam")
public class ExamExam extends ExamBaseEntity {

    /** 考试名称 */
    private String name;

    /** 试卷ID */
    private Long paperId;

    /** 考试类型 */
    private String kind;

    /** 生命周期状态 */
    private String status;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;
}
