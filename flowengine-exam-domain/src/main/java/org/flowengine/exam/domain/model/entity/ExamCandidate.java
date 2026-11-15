package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_candidate 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_candidate")
public class ExamCandidate extends ExamBaseEntity {

    /** 姓名 */
    private String name;

    /** 工号 */
    private String empNo;

    /** 部门 */
    private String dept;

    /** 状态 */
    private String status;
}
