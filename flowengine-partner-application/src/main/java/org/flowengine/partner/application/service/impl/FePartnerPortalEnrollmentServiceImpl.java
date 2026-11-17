package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerPortalEnrollmentCmd;
import org.flowengine.partner.application.service.FePartnerPortalEnrollmentService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.enums.PartnerEnrollmentStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 课程报名应用服务（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：只注入 Repository 端口（报名端口 + 课程端口 + 主档端口）。
 *
 * <p>报名守卫序逐字搬 demo enrollCourse：课程存在（「课程不存在」）→ 不重复报名
 * （「该课程已在学习中，请勿重复报名」，重复判定＝存在未过期的学习中记录）；
 * 伙伴存在为后端防御补充（门户伙伴必在主档，§5.13）。缺省 enrolled/progress=0/enrolledAt=今日。
 *
 * <p>学习推进逐字搬 demo studyCourse：只有学习中可推进；报名超 90 天未完成惰性置 expired
 * 并拦截「学习已过期，请重新报名」；每次 +25，满 100 自动结业颁证
 * （certNo=CERT-{课程 code}-{年}-{雪花 id}，certValidTo=结业日 +365 天）。
 * 门户身份裁剪：列表按 partnerId 过滤；动作冲突 update==0 → 乐观锁文案。
 */
@Slf4j
@Service("partnerPortalEnrollmentService")
@RequiredArgsConstructor
public class FePartnerPortalEnrollmentServiceImpl implements FePartnerPortalEnrollmentService {

    private final FePartnerPortalEnrollmentRepository enrollmentRepository;
    private final FePartnerPortalCourseRepository courseRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "报名记录不存在";
    private static final String ID_REQUIRED = "报名 id 不能为空";

    @Override
    public PageResult<FePartnerPortalEnrollment> page(int pageNum, int pageSize, Long partnerId) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return enrollmentRepository.selectPage(num, size, partnerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long enroll(PartnerPortalEnrollmentCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("报名信息不能为空");
        }
        FePartner partner = cmd.getPartnerId() == null ? null : partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请选择伙伴");
        }
        FePartnerPortalCourse course = cmd.getCourseId() == null ? null : courseRepository.selectById(cmd.getCourseId());
        if (course == null) {
            throw new ServiceException("课程不存在");
        }
        LocalDate now = PortalLearningCalc.today();
        List<FePartnerPortalEnrollment> existing =
                enrollmentRepository.selectByPartnerAndCourse(cmd.getPartnerId(), cmd.getCourseId());
        boolean active = existing.stream().anyMatch(e ->
                PartnerEnrollmentStatusEnum.ENROLLED.getCode().equals(e.getStatus())
                        && !PortalLearningCalc.isEnrollmentExpired(e.getEnrolledAt(), now));
        if (active) {
            throw new ServiceException("该课程已在学习中，请勿重复报名");
        }
        FePartnerPortalEnrollment entity = new FePartnerPortalEnrollment()
                .setPartnerId(cmd.getPartnerId())
                .setCourseId(cmd.getCourseId())
                .setStatus(PartnerEnrollmentStatusEnum.ENROLLED.getCode())
                .setProgress(0)
                .setEnrolledAt(PortalLearningCalc.formatDate(now))
                .setVersion(1);
        stampCreate(entity);
        return enrollmentRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String progress(Long id) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerPortalEnrollment e = enrollmentRepository.selectById(id);
        if (e == null) {
            throw new ServiceException(NOT_FOUND);
        }
        if (!PartnerEnrollmentStatusEnum.ENROLLED.getCode().equals(e.getStatus())) {
            throw new ServiceException("只有学习中的课程可以推进进度");
        }
        LocalDate now = PortalLearningCalc.today();
        if (PortalLearningCalc.isEnrollmentExpired(e.getEnrolledAt(), now)) {
            e.setStatus(PartnerEnrollmentStatusEnum.EXPIRED.getCode());
            stampUpdate(e);
            enrollmentRepository.update(e);
            throw new ServiceException("学习已过期，请重新报名");
        }
        int progress = Math.min(PortalLearningCalc.PROGRESS_MAX,
                (e.getProgress() == null ? 0 : e.getProgress()) + PortalLearningCalc.STUDY_STEP);
        e.setProgress(progress);
        if (progress >= PortalLearningCalc.PROGRESS_MAX) {
            FePartnerPortalCourse course = courseRepository.selectById(e.getCourseId());
            String courseCode = course == null ? "GEN" : course.getCode();
            String courseTitle = course == null ? "课程" : course.getTitle();
            e.setStatus(PartnerEnrollmentStatusEnum.COMPLETED.getCode());
            e.setCompletedAt(PortalLearningCalc.formatDate(now));
            e.setCertNo("CERT-" + courseCode + "-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr());
            e.setCertValidTo(PortalLearningCalc.formatDate(PortalLearningCalc.nextCertValidTo(now)));
            stampUpdate(e);
            if (enrollmentRepository.update(e) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            return "「" + courseTitle + "」已结业，证书 " + e.getCertNo() + " 已颁发";
        }
        stampUpdate(e);
        if (enrollmentRepository.update(e) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "学习进度 " + progress + "%";
    }

    // ==================== 内部工具 ====================

    private void stampCreate(FePartnerPortalEnrollment e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPortalEnrollment e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}
