package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.cmd.PartnerExamRecordCmd;
import org.flowengine.partner.application.service.FePartnerExamRecordService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.application.support.TrainingCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.enums.PartnerEnrollmentStatusEnum;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;
import org.flowengine.partner.domain.repository.FePartnerExamRecordRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 考试记录应用服务（契约 05 卷 §5.5 专项族 training）。
 * 20261116-chenweihua：只注入 Repository 端口（考试端口 + 报名端口 + 课程端口 + 主档端口）。
 *
 * <p>登记守卫序逐字搬 demo checkExam：报名存在/已结业→分数（空/0–100 整数）→考官→
 * （已结业时）已通过不可重考/补考次数上限，外壳「考试登记被拦截：」+ join「；」。
 * attempt=既有考试数 +1（同伙伴同课程累加），examAt=今日，partnerId/courseId 取自报名。
 * 回裁决文案「考试已登记：{伙伴} · {课程} {分} 分，{通过/未通过 + 剩余机会}」。
 */
@Slf4j
@Service("partnerExamRecordService")
@RequiredArgsConstructor
public class FePartnerExamRecordServiceImpl implements FePartnerExamRecordService {

    private final FePartnerExamRecordRepository examRepository;
    private final FePartnerPortalEnrollmentRepository enrollmentRepository;
    private final FePartnerPortalCourseRepository courseRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";

    @Override
    public PageResult<FePartnerExamRecord> page(int pageNum, int pageSize, FePartnerExamRecordQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return examRepository.selectPage(num, size, query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String record(PartnerExamRecordCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("考试信息不能为空");
        }
        FePartnerPortalEnrollment e = cmd.getEnrollmentId() == null
                ? null : enrollmentRepository.selectById(cmd.getEnrollmentId());
        boolean completed = e != null && PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus());
        List<FePartnerExamRecord> exams = new ArrayList<>();
        List<String> issues = new ArrayList<>();
        if (e == null) {
            issues.add("请选择已结业的报名记录");
        } else if (!completed) {
            issues.add("只有已结业的课程才能参加考试");
        }
        if (cmd.getScore() == null) {
            issues.add("请填写考试分数");
        } else if (cmd.getScore() < 0 || cmd.getScore() > 100) {
            issues.add("分数必须是 0–100 的整数");
        }
        if (cmd.getExaminer() == null || cmd.getExaminer().isBlank()) {
            issues.add("请填写考官");
        }
        if (completed) {
            exams = examRepository.selectByPartnerAndCourse(e.getPartnerId(), e.getCourseId());
            boolean passed = exams.stream().anyMatch(x -> x.getScore() != null && x.getScore() >= TrainingCalc.EXAM_PASS_SCORE);
            if (passed) {
                issues.add("该课程已通过考试，无需重复参加");
            }
            if (exams.size() >= TrainingCalc.EXAM_MAX_ATTEMPTS) {
                issues.add("补考次数已用完（最多 " + TrainingCalc.EXAM_MAX_ATTEMPTS + " 次），请联系培训管理员");
            }
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("考试登记被拦截：" + String.join("；", issues));
        }
        int attempt = exams.size() + 1;
        FePartnerExamRecord entity = new FePartnerExamRecord()
                .setPartnerId(e.getPartnerId())
                .setCourseId(e.getCourseId())
                .setEnrollmentId(e.getId())
                .setScore(cmd.getScore())
                .setAttempt(attempt)
                .setExamAt(PortalLearningCalc.formatDate(PortalLearningCalc.today()))
                .setExaminer(cmd.getExaminer().trim())
                .setVersion(1);
        stampCreate(entity);
        examRepository.insert(entity);

        FePartner partner = partnerRepository.selectById(e.getPartnerId());
        String partnerName = partner == null || partner.getShortName() == null
                ? String.valueOf(e.getPartnerId()) : partner.getShortName();
        FePartnerPortalCourse course = courseRepository.selectById(e.getCourseId());
        String courseTitle = course == null ? String.valueOf(e.getCourseId()) : course.getTitle();
        String verdict = TrainingCalc.examVerdict(cmd.getScore(), attempt);
        return "考试已登记：" + partnerName + " · " + courseTitle + " " + cmd.getScore() + " 分，" + verdict;
    }

    // ==================== 内部工具 ====================

    private void stampCreate(FePartnerExamRecord e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}