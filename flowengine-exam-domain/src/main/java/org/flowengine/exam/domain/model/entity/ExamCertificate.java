package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_certificate 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_certificate")
public class ExamCertificate extends ExamBaseEntity {

    /** 考试ID */
    private Long examId;

    /** 考生ID */
    private Long candidateId;

    /** 成绩ID */
    private Long scoreId;

    /** 证书编号 */
    private String certNo;

    /** 证书状态 */
    private String status;
}
