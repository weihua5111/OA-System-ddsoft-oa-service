package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_question 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_question")
public class ExamQuestion extends ExamBaseEntity {

    /** 题型 */
    private String type;

    /** 分类ID */
    private Long categoryId;

    /** 难度1-5 */
    private Integer difficulty;

    /** 状态 */
    private String status;

    /** 题干 */
    private String stem;
}
