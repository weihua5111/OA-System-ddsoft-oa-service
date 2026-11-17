package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.partner.application.dto.PartnerTrainingGateRowDTO;
import org.flowengine.partner.application.dto.PartnerTrainingMetricsDTO;
import org.flowengine.partner.application.service.impl.FePartnerTrainingGateServiceImpl;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerEcoCertRepository;
import org.flowengine.partner.domain.repository.FePartnerExamRecordRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerTrainingPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 培训闸门与指标应用服务契约口径测试（契约 05 卷 §5.5 闸门后端判定，真源 demo/training.ts gateRows/trainingMetrics）。
 * 20261116-chenweihua：钉住每证一行 12 字段、必修有效结业计数、金牌/合规门禁逐字文案、合规适用 certified+、
 * 临期证书 ≤60 天、伙伴名回退 id；指标计划完成率/考试通过率/首考通过率四位与空样本 null、金牌达标数、合规风险数。
 * 一次性批量加载（selectAlive/selectByIds）避免 N+1。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@Tag("dev")
@Tag("local")
class FePartnerTrainingGateServiceImplTest {

    private final FakeEcoCertRepository ecoCertRepo = new FakeEcoCertRepository();
    private final FakeEnrollmentRepository enrollmentRepo = new FakeEnrollmentRepository();
    private final FakeCourseRepository courseRepo = new FakeCourseRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FakePlanRepository planRepo = new FakePlanRepository();
    private final FakeExamRepository examRepo = new FakeExamRepository();
    private final FePartnerTrainingGateServiceImpl service =
            new FePartnerTrainingGateServiceImpl(ecoCertRepo, enrollmentRepo, courseRepo, partnerRepo, planRepo, examRepo);

    // ==================== ① 门禁总表 ====================

    @Test
    void 门禁总表_空认证_空表() {
        assertTrue(service.gateRows().isEmpty(), "无认证 → 空表");
    }

    @Test
    void 门禁总表_每证一行_字段与门禁文案() {
        // 课程：9101 必修、9102 非必修、9105 必修且合规课 CMP-401 → requiredTotal=2
        courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型", true);
        courseRepo.seed(9102L, "PRD-102", "商务礼仪", false);
        courseRepo.seed(9105L, "CMP-401", "合规与反商业贿赂", true);
        partnerRepo.seed(1L, "华信");
        partnerRepo.seed(2L, null);
        ecoCertRepo.seed(1L, "gold", "active", daysAhead(100));
        ecoCertRepo.seed(2L, "registered", "active", daysAhead(100));
        // 伙伴1：9101+9105 必修有效结业（requiredDone=2），9105 合规有效结业，9102 临期证书
        enrollmentRepo.seed(1L, 9101L, "completed", 100, daysAhead(100));
        enrollmentRepo.seed(1L, 9105L, "completed", 100, daysAhead(100));
        enrollmentRepo.seed(1L, 9102L, "completed", 100, daysAhead(10));

        List<PartnerTrainingGateRowDTO> rows = service.gateRows();
        assertEquals(2, rows.size(), "每证一行");

        PartnerTrainingGateRowDTO r1 = rows.get(0);
        assertEquals(Long.valueOf(1L), r1.getPartnerId());
        assertEquals("华信", r1.getPartner());
        assertEquals("金牌伙伴", r1.getCertLevel(), "等级中文标签");
        assertEquals("active", r1.getCertStatus());
        assertEquals(daysAhead(100), r1.getCertValidTo());
        assertEquals(Integer.valueOf(2), r1.getRequiredDone());
        assertEquals(Integer.valueOf(2), r1.getRequiredTotal());
        assertTrue(r1.getGold().getPassed(), "2 门必修有效结业 → 金牌达标");
        assertTrue(r1.getCompliance().getPassed(), "合规课有效结业");
        assertTrue(r1.getComplianceRequired(), "gold active 触发合规门禁");
        assertEquals(Integer.valueOf(1), r1.getExpiringCerts(), "9102 证书剩 10 天临期");

        PartnerTrainingGateRowDTO r2 = rows.get(1);
        assertEquals(Long.valueOf(2L), r2.getPartnerId());
        assertEquals("2", r2.getPartner(), "无简称回退 id");
        assertEquals("注册伙伴", r2.getCertLevel());
        assertEquals(Integer.valueOf(0), r2.getRequiredDone());
        assertFalse(r2.getGold().getPassed());
        assertEquals(List.of("必修有效结业 0/2 门，缺口 2 门"), r2.getGold().getReasons());
        assertFalse(r2.getCompliance().getPassed());
        assertEquals(List.of("合规必修未报名"), r2.getCompliance().getReasons());
        assertFalse(r2.getComplianceRequired(), "registered 不强制合规");
        assertEquals(Integer.valueOf(0), r2.getExpiringCerts());
    }

    @Test
    void 门禁总表_合规证书过期_风险文案() {
        courseRepo.seed(9105L, "CMP-401", "合规与反商业贿赂", true);
        partnerRepo.seed(1L, "华信");
        ecoCertRepo.seed(1L, "certified", "active", daysAhead(100));
        enrollmentRepo.seed(1L, 9105L, "completed", 100, daysAgo(1));

        PartnerTrainingGateRowDTO row = service.gateRows().get(0);
        assertEquals(Integer.valueOf(0), row.getRequiredDone(), "证书过期 → 必修结业失效");
        assertFalse(row.getCompliance().getPassed());
        assertEquals(List.of("合规证书已过期，需复训"), row.getCompliance().getReasons());
        assertTrue(row.getComplianceRequired(), "certified active 触发合规");
        assertFalse(row.getGold().getPassed());
    }

    // ==================== ② 指标卡 ====================

    @Test
    void 指标_全量统计与比率四位() {
        courseRepo.seed(9101L, "PRD-101", "电气件", true);
        courseRepo.seed(9105L, "CMP-401", "合规", true);
        // 计划：逾期1 + 活跃2（含逾期）+ 完成1 + 取消1 → effective=3
        planRepo.seed(1L, "in_progress", daysAgo(10));
        planRepo.seed(1L, "planned", daysAhead(10));
        planRepo.seed(2L, "completed", daysAgo(5));
        planRepo.seed(2L, "cancelled", daysAgo(5));
        // 考试：3 场，通过2（85/90），首考2 场全通过（attempt1 的 85/90）
        examRepo.seed(1L, 9101L, 85, 1);
        examRepo.seed(1L, 9101L, 50, 2);
        examRepo.seed(2L, 9105L, 90, 1);
        // 认证：伙伴1 gold active、伙伴2 certified active
        ecoCertRepo.seed(1L, "gold", "active", daysAhead(100));
        ecoCertRepo.seed(2L, "certified", "active", daysAhead(100));
        // 伙伴1：9101+9105 必修有效结业 → 金牌达标；合规有效结业
        enrollmentRepo.seed(1L, 9101L, "completed", 100, daysAhead(100));
        enrollmentRepo.seed(1L, 9105L, "completed", 100, daysAhead(100));
        // 伙伴2：9105 合规学习中（风险）；9101 必修有效结业但仅1门（不金牌）且临期
        enrollmentRepo.seed(2L, 9105L, "enrolled", 40, null);
        enrollmentRepo.seed(2L, 9101L, "completed", 100, daysAhead(30));

        PartnerTrainingMetricsDTO m = service.metrics();
        assertEquals(Integer.valueOf(4), m.getTotalPlans());
        assertEquals(Integer.valueOf(1), m.getOverduePlans());
        assertEquals(Integer.valueOf(2), m.getActivePlans());
        assertEquals(Integer.valueOf(1), m.getCompletedPlans());
        assertEquals(new BigDecimal("0.3333"), m.getPlanCompletionRate(), "completed/非cancelled=1/3");
        assertEquals(Integer.valueOf(3), m.getExamCount());
        assertEquals(new BigDecimal("0.6667"), m.getExamPassRate(), "通过2/全部3");
        assertEquals(new BigDecimal("1.0000"), m.getFirstAttemptPassRate(), "首考通过2/首考2");
        assertEquals(Integer.valueOf(1), m.getGoldEligible(), "仅伙伴1金牌达标");
        assertEquals(Integer.valueOf(1), m.getComplianceRisk(), "伙伴2合规未结业");
        assertEquals(Integer.valueOf(1), m.getExpiringCerts(), "伙伴2 9101 证书剩30天");
    }

    @Test
    void 指标_空样本_比率null() {
        PartnerTrainingMetricsDTO m = service.metrics();
        assertEquals(Integer.valueOf(0), m.getTotalPlans());
        assertEquals(Integer.valueOf(0), m.getOverduePlans());
        assertEquals(Integer.valueOf(0), m.getActivePlans());
        assertEquals(Integer.valueOf(0), m.getCompletedPlans());
        assertNull(m.getPlanCompletionRate(), "无有效计划 null");
        assertEquals(Integer.valueOf(0), m.getExamCount());
        assertNull(m.getExamPassRate(), "无考试 null");
        assertNull(m.getFirstAttemptPassRate(), "无首考 null");
        assertEquals(Integer.valueOf(0), m.getGoldEligible());
        assertEquals(Integer.valueOf(0), m.getComplianceRisk());
        assertEquals(Integer.valueOf(0), m.getExpiringCerts());
    }

    // ==================== 测试辅助 ====================

    private static String daysAgo(long days) {
        return PortalLearningCalc.formatDate(LocalDate.now().minusDays(days));
    }

    private static String daysAhead(long days) {
        return PortalLearningCalc.formatDate(LocalDate.now().plusDays(days));
    }

    // ==================== fake 仓储（闸门只读，selectAlive/selectByIds 批量） ====================

    private static final class FakeEcoCertRepository implements FePartnerEcoCertRepository {
        private final Map<Long, FePartnerEcoCert> rows = new LinkedHashMap<>();
        private long idSeq = 8000L;

        void seed(Long partnerId, String level, String status, String validTo) {
            FePartnerEcoCert c = new FePartnerEcoCert();
            c.setId(++idSeq);
            c.setPartnerId(partnerId);
            c.setLevel(level);
            c.setStatus(status);
            c.setValidTo(validTo);
            c.setVersion(1);
            c.setDelFlag("0");
            rows.put(c.getId(), c);
        }

        @Override
        public List<FePartnerEcoCert> selectAlive() {
            return rows.values().stream().filter(c -> !"1".equals(c.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerEcoCert> selectPage(int pageNum, int pageSize) {
            throw new UnsupportedOperationException("闸门测试不使用认证分页");
        }

        @Override
        public FePartnerEcoCert selectById(Long id) {
            throw new UnsupportedOperationException("闸门测试不按 id 查认证");
        }

        @Override
        public Long insert(FePartnerEcoCert entity) {
            throw new UnsupportedOperationException("闸门测试用 seed 播种认证");
        }

        @Override
        public int update(FePartnerEcoCert entity) {
            throw new UnsupportedOperationException("闸门测试不改认证");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("闸门测试不删认证");
        }
    }

    private static final class FakeEnrollmentRepository implements FePartnerPortalEnrollmentRepository {
        private final Map<Long, FePartnerPortalEnrollment> rows = new LinkedHashMap<>();
        private long idSeq = 6100L;

        void seed(Long partnerId, Long courseId, String status, int progress, String certValidTo) {
            FePartnerPortalEnrollment e = new FePartnerPortalEnrollment();
            e.setId(++idSeq);
            e.setPartnerId(partnerId);
            e.setCourseId(courseId);
            e.setStatus(status);
            e.setProgress(progress);
            e.setCertValidTo(certValidTo);
            e.setVersion(1);
            e.setDelFlag("0");
            rows.put(e.getId(), e);
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAlive() {
            return rows.values().stream().filter(e -> !"1".equals(e.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalEnrollment> selectPage(int pageNum, int pageSize, Long partnerId) {
            throw new UnsupportedOperationException("闸门测试不使用报名分页");
        }

        @Override
        public FePartnerPortalEnrollment selectById(Long id) {
            throw new UnsupportedOperationException("闸门测试不按 id 查报名");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            throw new UnsupportedOperationException("闸门测试不按伙伴课程查报名");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAliveByPartner(Long partnerId) {
            throw new UnsupportedOperationException("闸门测试不用 selectAliveByPartner");
        }

        @Override
        public Long insert(FePartnerPortalEnrollment entity) {
            throw new UnsupportedOperationException("闸门测试用 seed 播种报名");
        }

        @Override
        public int update(FePartnerPortalEnrollment entity) {
            throw new UnsupportedOperationException("闸门测试不改报名");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("闸门测试不删报名");
        }
    }

    private static final class FakeCourseRepository implements FePartnerPortalCourseRepository {
        private final Map<Long, FePartnerPortalCourse> rows = new LinkedHashMap<>();

        void seed(Long id, String code, String title, boolean required) {
            FePartnerPortalCourse c = new FePartnerPortalCourse();
            c.setId(id).setCode(code).setTitle(title).setRequired(required).setVersion(1).setDelFlag("0");
            rows.put(id, c);
        }

        @Override
        public List<FePartnerPortalCourse> selectAlive() {
            return rows.values().stream().filter(c -> !"1".equals(c.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public FePartnerPortalCourse selectById(Long id) {
            throw new UnsupportedOperationException("闸门测试不按 id 查课程");
        }

        @Override
        public PageResult<FePartnerPortalCourse> selectPage(int pageNum, int pageSize) {
            throw new UnsupportedOperationException("闸门测试不使用课程分页");
        }

        @Override
        public FePartnerPortalCourse selectByCode(String code) {
            throw new UnsupportedOperationException("闸门测试不按 code 查课程");
        }

        @Override
        public Long insert(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("闸门测试用 seed 播种课程");
        }

        @Override
        public int update(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("闸门测试不改课程");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("闸门测试不删课程");
        }
    }

    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void seed(Long id, String shortName) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setShortName(shortName);
            rows.put(id, p);
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            if (ids == null || ids.isEmpty()) {
                return new ArrayList<>();
            }
            return ids.stream().map(rows::get).filter(p -> p != null).collect(Collectors.toList());
        }

        @Override
        public FePartner selectById(Long id) {
            throw new UnsupportedOperationException("闸门测试批量查主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("闸门测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("闸门测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("闸门测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("闸门测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("闸门测试不查信用代码");
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("闸门测试不做 scope 收敛");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("闸门测试不按 scope 查主档");
        }
    }

    private static final class FakePlanRepository implements FePartnerTrainingPlanRepository {
        private final Map<Long, FePartnerTrainingPlan> rows = new LinkedHashMap<>();
        private long idSeq = 7100L;

        void seed(Long partnerId, String status, String targetDate) {
            FePartnerTrainingPlan p = new FePartnerTrainingPlan();
            p.setId(++idSeq);
            p.setPartnerId(partnerId);
            p.setStatus(status);
            p.setTargetDate(targetDate);
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(p.getId(), p);
        }

        @Override
        public List<FePartnerTrainingPlan> selectAlive() {
            return rows.values().stream().filter(p -> !"1".equals(p.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerTrainingPlan> selectPage(int pageNum, int pageSize, FePartnerTrainingPlanQuery query) {
            throw new UnsupportedOperationException("闸门测试不使用计划分页");
        }

        @Override
        public FePartnerTrainingPlan selectById(Long id) {
            throw new UnsupportedOperationException("闸门测试不按 id 查计划");
        }

        @Override
        public List<FePartnerTrainingPlan> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            throw new UnsupportedOperationException("闸门测试不按伙伴课程查计划");
        }

        @Override
        public Long insert(FePartnerTrainingPlan entity) {
            throw new UnsupportedOperationException("闸门测试用 seed 播种计划");
        }

        @Override
        public int update(FePartnerTrainingPlan entity) {
            throw new UnsupportedOperationException("闸门测试不改计划");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("闸门测试不删计划");
        }
    }

    private static final class FakeExamRepository implements FePartnerExamRecordRepository {
        private final Map<Long, FePartnerExamRecord> rows = new LinkedHashMap<>();
        private long idSeq = 7200L;

        void seed(Long partnerId, Long courseId, int score, int attempt) {
            FePartnerExamRecord x = new FePartnerExamRecord();
            x.setId(++idSeq);
            x.setPartnerId(partnerId);
            x.setCourseId(courseId);
            x.setScore(score);
            x.setAttempt(attempt);
            x.setVersion(1);
            x.setDelFlag("0");
            rows.put(x.getId(), x);
        }

        @Override
        public List<FePartnerExamRecord> selectAlive() {
            return rows.values().stream().filter(x -> !"1".equals(x.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerExamRecord> selectPage(int pageNum, int pageSize, FePartnerExamRecordQuery query) {
            throw new UnsupportedOperationException("闸门测试不使用考试分页");
        }

        @Override
        public FePartnerExamRecord selectById(Long id) {
            throw new UnsupportedOperationException("闸门测试不按 id 查考试");
        }

        @Override
        public List<FePartnerExamRecord> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            throw new UnsupportedOperationException("闸门测试不按伙伴课程查考试");
        }

        @Override
        public Long insert(FePartnerExamRecord entity) {
            throw new UnsupportedOperationException("闸门测试用 seed 播种考试");
        }

        @Override
        public int update(FePartnerExamRecord entity) {
            throw new UnsupportedOperationException("闸门测试不改考试");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("闸门测试不删考试");
        }
    }
}