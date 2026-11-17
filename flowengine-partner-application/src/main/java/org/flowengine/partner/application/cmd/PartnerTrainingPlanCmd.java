package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 培训计划创建入参（契约 05 卷 §5.5 POST /partner/training/plan，training.ts PlanInput）。
 * 20261116-chenweihua：partnerId/courseId/owner/targetDate 必填，note 选填。
 */
@Data
public class PartnerTrainingPlanCmd {

    /** 伙伴主档 id */
    private Long partnerId;

    /** 课程目录 id */
    private Long courseId;

    /** 负责人 */
    private String owner;

    /** 目标完成日期 yyyy-MM-dd */
    private String targetDate;

    /** 备注（选填） */
    private String note;
}