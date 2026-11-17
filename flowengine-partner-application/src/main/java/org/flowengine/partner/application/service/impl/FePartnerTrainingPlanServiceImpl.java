package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerTrainingPlanCmd;
import org.flowengine.partner.application.service.FePartnerTrainingPlanService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.application.support.TrainingCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.enums.PartnerEnrollmentStatusEnum;
import org.flowengine.partner.domain.enums.PartnerTrainingPlanStatusEnum;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerTrainingPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 培训计划应用服务（契约 05 卷 §5.5 专项族 training）。
 * 20261116-chenweihua：只注入 Repository 端口（计划端口 + 报名端口 + 课程端口）。
 *
 * <p>创建守卫序逐字搬 demo checkPlan：伙伴→课程→负责人→目标日期（空/早于今天）→活跃计划重复，
 * 外壳「培训计划创建被拦截：」+ join「；」。缺省 planned/createdAt=今日/version=1，
 * planNo=TP-{年}-{雪花 id}。状态机三动作守卫与文案逐字 demo。
 *
 * <p>完成计划跨域门禁：对应报名必须 completed，否则点名「尚未结业（当前：{planStudyState}）」；
 * 派生逾期字段（isPlanOverdue/planOverdueDays）列表填充不落库。动作冲突 update==0 → 乐观锁文案。
 */
@Slf4j
@Service("partnerTrainingPlanService")
@RequiredArgsConstructor
public class FePartnerTrainingPlanServiceImpl implements FePartnerTrainingPlanService {

    private final FePartnerTrainingPlanRepository planRepository;
    private final FePartnerPortalEnrollmentRepository enrollmentRepository;
    private final FePartnerPortalCourseRepository courseRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "培训计划不存在";
    private static final String ID_REQUIRED = "计划 id 不能为空";

    @Override
    public PageResult<FePartnerTrainingPlan> page(int pageNum, int pageSize, FePartnerTrainingPlanQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        PageResult<FePartnerTrainingPlan> result = planRepository.selectPage(num, size, query);
        LocalDate now = PortalLearningCalc.today();
        for (FePartnerTrainingPlan p : result.getRows()) {
            p.setIsPlanOverdue(TrainingCalc.isPlanOverdue(p.getStatus(), p.getTargetDate(), now));
            p.setPlanOverdueDays(TrainingCalc.planOverdueDays(p.getStatus(), p.getTargetDate(), now));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerTrainingPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("培训计划信息不能为空");
        }
        LocalDate now = PortalLearningCalc.today();
        List<String> issues = new ArrayList<>();
        if (cmd.getPartnerId() == null) {
            issues.add("请选择伙伴");
        }
        if (cmd.getCourseId() == null) {
            issues.add("请选择课程");
        }
        if (cmd.getOwner() == null || cmd.getOwner().isBlank()) {
            issues.add("请填写负责人");
        }
        if (cmd.getTargetDate() == null || cmd.getTargetDate().isBlank()) {
            issues.add("请选择目标完成日期");
        } else if (PortalLearningCalc.daysSince(cmd.getTargetDate(), now) > 0) {
            issues.add("目标日期不能早于今天");
        }
        if (cmd.getPartnerId() != null && cmd.getCourseId() != null) {
            FePartnerTrainingPlan dup = planRepository.selectByPartnerAndCourse(cmd.getPartnerId(), cmd.getCourseId())
                    .stream().filter(p -> isActive(p.getStatus())).findFirst().orElse(null);
            if (dup != null) {
                issues.add("该伙伴此课程已有活跃计划 " + dup.getPlanNo() + "，请勿重复创建");
            }
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("培训计划创建被拦截：" + String.join("；", issues));
        }
        FePartnerTrainingPlan entity = new FePartnerTrainingPlan()
                .setPlanNo("TP-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setCourseId(cmd.getCourseId())
                .setOwner(cmd.getOwner().trim())
                .setTargetDate(cmd.getTargetDate())
                .setStatus(PartnerTrainingPlanStatusEnum.PLANNED.getCode())
                .setCreatedAt(PortalLearningCalc.formatDate(now))
                .setNote(cmd.getNote() == null || cmd.getNote().isBlank() ? null : cmd.getNote().trim())
                .setVersion(1);
        stampCreate(entity);
        return planRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String start(Long id) {
        FePartnerTrainingPlan p = requirePlan(id);
        if (!PartnerTrainingPlanStatusEnum.PLANNED.getCode().equals(p.getStatus())) {
            throw new ServiceException("只有待启动的计划可以启动");
        }
        p.setStatus(PartnerTrainingPlanStatusEnum.IN_PROGRESS.getCode());
        stampUpdate(p);
        if (planRepository.update(p) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "计划 " + p.getPlanNo() + " 已启动，请跟进伙伴学习进度";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String complete(Long id) {
        FePartnerTrainingPlan p = requirePlan(id);
        if (!isActive(p.getStatus())) {
            throw new ServiceException("只有进行中的计划可以完成");
        }
        LocalDate now = PortalLearningCalc.today();
        List<FePartnerPortalEnrollment> enrollments =
                enrollmentRepository.selectByPartnerAndCourse(p.getPartnerId(), p.getCourseId());
        FePartnerPortalEnrollment completed = enrollments.stream()
                .filter(e -> PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus()))
                .findFirst().orElse(null);
        if (completed == null) {
            FePartnerPortalCourse course = courseRepository.selectById(p.getCourseId());
            String courseTitle = course == null ? String.valueOf(p.getCourseId()) : course.getTitle();
            throw new ServiceException("「" + courseTitle + "」尚未结业（当前：" + planStudyState(enrollments, now)
                    + "），请先完成学习再关闭计划");
        }
        p.setStatus(PartnerTrainingPlanStatusEnum.COMPLETED.getCode());
        p.setCompletedAt(PortalLearningCalc.formatDate(now));
        stampUpdate(p);
        if (planRepository.update(p) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        String certNo = completed.getCertNo() == null ? "—" : completed.getCertNo();
        return "计划 " + p.getPlanNo() + " 已完成，结业证书 " + certNo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String cancel(Long id, String reason) {
        FePartnerTrainingPlan p = requirePlan(id);
        if (!isActive(p.getStatus())) {
            throw new ServiceException("只有未完成的计划可以取消");
        }
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("请填写取消原因，便于追溯");
        }
        p.setStatus(PartnerTrainingPlanStatusEnum.CANCELLED.getCode());
        p.setNote("取消原因：" + reason.trim());
        stampUpdate(p);
        if (planRepository.update(p) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "计划 " + p.getPlanNo() + " 已取消";
    }

    // ==================== 内部工具 ====================

    private FePartnerTrainingPlan requirePlan(Long id) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerTrainingPlan p = planRepository.selectById(id);
        if (p == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return p;
    }

    /** 活跃态：待启动 / 进行中（可启动完成取消的状态集合） */
    private boolean isActive(String status) {
        return PartnerTrainingPlanStatusEnum.PLANNED.getCode().equals(status)
                || PartnerTrainingPlanStatusEnum.IN_PROGRESS.getCode().equals(status);
    }

    /** 计划对应报名进度文案（demo planStudyState 逐字）：未报名 / 学习 x% / 已结业 / 报名过期 */
    private String planStudyState(List<FePartnerPortalEnrollment> enrollments, LocalDate now) {
        if (enrollments.isEmpty()) {
            return "未报名";
        }
        FePartnerPortalEnrollment e = enrollments.get(0);
        if (PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus())) {
            return "已结业";
        }
        if (PartnerEnrollmentStatusEnum.EXPIRED.getCode().equals(e.getStatus())
                || PortalLearningCalc.isEnrollmentExpired(e.getEnrolledAt(), now)) {
            return "报名过期";
        }
        int progress = e.getProgress() == null ? 0 : e.getProgress();
        return "学习 " + progress + "%";
    }

    private void stampCreate(FePartnerTrainingPlan p) {
        p.setDelFlag(FLAG_OFF);
        p.setCreateBy(PartnerAudit.username());
        p.setCreateTime(LocalDateTime.now());
        p.setUpdateBy(PartnerAudit.username());
        p.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerTrainingPlan p) {
        p.setUpdateBy(PartnerAudit.username());
        p.setUpdateTime(LocalDateTime.now());
    }
}