package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrTrainingEnrollmentCmd;
import org.flowengine.hr.application.talent.query.HrTrainingEnrollmentQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;

import java.util.List;

/**
 * 培训报名应用服务接口（资源 trainingEnrollment）。
 * 20261117-chenweihua：create=报名（仅启用中计划、课程属计划组合、员工在职且落适用部门、
 * 三键 (planId,courseId,userId) 非取消态防重——uk_hr_training_enrollment 部分唯一索引库级兜底、
 * 名额每计划每课程 10 人非取消计数（DTO 冻结无名额字段，enrollment.vue 演示口径常量承接）），
 * 服务端置 enrolled/score=0/credits=0/certificate=[]；update 承载状态机：enrolled→attended 签到 /
 * attended→completed 完成登记（成绩 0~100、学分非负、证书必传）/ enrolled→cancelled 取消释放名额；
 * planId/courseId/userId 不可迁移；completed 学分档案沉淀与 creditsSum 联动归 T5；
 * 通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 * B3-T5：cancel 自助取消专用端点（hr:trn:view + 本人或 TRN_EDIT 维护权，enrollment.vue canCancel），
 * 仅 enrolled 可取消、cancelled 幂等短路、释放名额（三键索引已排除 cancelled）、留痕专用端点写。
 */
public interface HrTrainingEnrollmentApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrTrainingEnrollment> page(int pageNum, int pageSize, HrTrainingEnrollmentQuery query);

    /** 详情，不存在抛「报名记录不存在或已删除」 */
    HrTrainingEnrollment detail(Long id);

    /** 新增（报名逐门校验+三键防重+名额校验，状态 enrolled），返回主键 */
    Long create(HrTrainingEnrollmentCmd cmd);

    /** 修改（乐观锁：revision 必带；签到/完成登记/取消按状态门分支） */
    void update(HrTrainingEnrollmentCmd cmd);

    /**
     * 自助取消（B3-T5 专用端点，enrollment.vue canCancel/cancelEnroll）：本人（enrollment.userId==登录人）
     * 或持 TRN_EDIT 维护权可取消；仅 enrolled 可取消，cancelled 幂等短路零写入；取消释放名额；
     * 非本人非维护权拒。留痕 entity=trainingEnrollment field=取消报名（专用端点写，无薪资不掩码）。
     */
    void cancel(Long id);

    /** 批量逻辑删除（已完成报名禁删——学分档案依据；取消请走取消状态流转） */
    void remove(List<Long> ids);
}
