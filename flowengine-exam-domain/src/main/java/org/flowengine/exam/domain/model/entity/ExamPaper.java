package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_paper 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_paper")
public class ExamPaper extends ExamBaseEntity {

    /** 试卷名称 */
    private String name;

    /** 组卷模式 */
    private String mode;

    /** 总分 */
    private BigDecimal totalScore;

    /** 及格分 */
    private BigDecimal passScore;
}
