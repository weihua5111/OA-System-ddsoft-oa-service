package org.flowengine.hr.application.talent.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 培训报名新增/修改入参（前端 HrTrainingEnrollment，types/api/hr/talent.ts L117-126）。
 * 20261117-chenweihua：create=报名（enrollment.vue resolveEnroll 口径：仅启用中计划、课程属计划组合、
 * 员工在职且落适用部门、三键 (planId,courseId,userId) 非取消态防重、名额每计划每课程 10 人非取消计数
 * ——DTO 冻结无名额字段，演示口径常量承接，真实名额待计划字段接入），服务端置 status=enrolled、
 * score/credits=0、certificate=[]，均不接受入参；update 承载状态机（enrolled→attended 签到 /
 * attended→completed 完成登记（成绩 0~100、学分非负、证书必传）/ enrolled→cancelled 取消释放名额）；
 * planId/courseId/userId 创建后不可迁移；completed 学分档案沉淀与 creditsSum 联动归 T5；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrTrainingEnrollmentCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 所属培训计划 hr_training_plan.id（创建必填，须启用中；不可修改） */
    private Long planId;

    /** 报名课程 hr_course.id（创建必填，须在计划 courseIds 组合内；不可修改） */
    private Long courseId;

    /** 报名员工 sys_user.user_id（创建必填，在职且落计划适用部门；不可修改） */
    private Long userId;

    /** 目标状态（修改携带：attended 签到 / completed 完成登记 / cancelled 取消；创建不接受） */
    private String status;

    /** 考核成绩（百分数 0~100；仅 attended→completed 完成登记门接受） */
    private BigDecimal score;

    /** 获得学分（非负；仅 attended→completed 完成登记门接受；creditsSum 只计 completed） */
    private BigDecimal credits;

    /** 结业证书附件 JSON 文本 [{name, url}]（契约 certificate），整块透传；完成登记必传非空 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String certificate;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
