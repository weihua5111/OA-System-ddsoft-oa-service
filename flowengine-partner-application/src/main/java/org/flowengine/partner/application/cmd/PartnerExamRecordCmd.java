package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 考试登记入参（契约 05 卷 §5.5 POST /partner/training/exam，training.ts ExamInput）。
 * 20261116-chenweihua：enrollmentId 须已结业报名；score 0–100 整数；examiner 必填。
 * partnerId/courseId 取自报名记录，不由入参传。
 */
@Data
public class PartnerExamRecordCmd {

    /** 报名记录 id（须已结业） */
    private Long enrollmentId;

    /** 考试分数 0–100 整数 */
    private Integer score;

    /** 考官 */
    private String examiner;
}