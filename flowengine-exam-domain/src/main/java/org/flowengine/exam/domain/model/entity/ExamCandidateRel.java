package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_candidate_rel 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_candidate_rel")
public class ExamCandidateRel extends ExamBaseEntity {

    /** 考试ID */
    private Long examId;

    /** 考生ID */
    private Long candidateId;

    /** 参考状态 */
    private String status;

    /** 准考证号 */
    private String ticketNo;

    /** 20261212-chenweihua：准考证号自发布服务收进实体——考试码 + 4 位补零序号（超 4 位不截断） */
    public static String ticketNo(String examCode, int seq) {
        return examCode + String.format("%04d", seq);
    }
}
