package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerExamRecordCmd;
import org.flowengine.partner.application.service.impl.FePartnerExamRecordServiceImpl;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerExamRecordRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 考试记录应用服务契约口径测试（契约 05 卷 §5.5 / 附录 A.100.12，真源 demo/training.ts recordExam）。
 * 20261116-chenweihua：钉住登记守卫序（报名存在/已结业→分数空/0–100→考官→已通过/补考上限）、
 * attempt 累加、examAt=今日、partnerId/courseId 取自报名、裁决文案逐字、伙伴/课程名回退 id、分页归一。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerExamRecordServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FakeExamRepository examRepo = new FakeExamRepository();
    private final FakeEnrollmentRepository enrollmentRepo = new FakeEnrollmentRepository();
    private final FakeCourseRepository courseRepo = new FakeCourseRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerExamRecordServiceImpl service =
            new FePartnerExamRecordServiceImpl(examRepo, enrollmentRepo, courseRepo, partnerRepo);

    // ==================== ① 登记守卫 ====================

    @Test
    void 登记_cmd为空_拦截() {
        assertEquals("考试信息不能为空",
                assertThrows(ServiceException.class, () -> service.record(null)).getMessage());
    }

    @Test
    void 登记_守卫序_报名分数考官() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            // 报名不存在 + 分数空 + 考官空（completed=false 不触发考试次数检查）
            assertEquals("考试登记被拦截：请选择已结业的报名记录；请填写考试分数；请填写考官",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(null, null, "  "))).getMessage());

            // 报名未结业
            enrollmentRepo.seed(6101L, 1L, 9101L, "enrolled");
            assertEquals("考试登记被拦截：只有已结业的课程才能参加考试",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, 90, "考官"))).getMessage());
        }
    }

    @Test
    void 登记_分数边界与考官必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 1L, 9101L, "completed");
            assertEquals("考试登记被拦截：请填写考试分数",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, null, "考官"))).getMessage());
            assertEquals("考试登记被拦截：分数必须是 0–100 的整数",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, -1, "考官"))).getMessage());
            assertEquals("考试登记被拦截：分数必须是 0–100 的整数；请填写考官",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, 101, "  "))).getMessage());
            // 0 与 100 边界合法（不触发分数问题；此处仅校验分数项不再报错）
            assertEquals("考试已登记：1 · 9101 0 分，未通过（通过线 80 分，剩余 2 次机会）",
                    service.record(examCmd(6101L, 0, "考官")));
        }
    }

    @Test
    void 登记_已通过不可重考() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 1L, 9101L, "completed");
            examRepo.seed(1L, 9101L, 85, 1);
            assertEquals("考试登记被拦截：该课程已通过考试，无需重复参加",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, 90, "考官"))).getMessage());
        }
    }

    @Test
    void 登记_补考次数上限() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 1L, 9101L, "completed");
            examRepo.seed(1L, 9101L, 50, 1);
            examRepo.seed(1L, 9101L, 60, 2);
            examRepo.seed(1L, 9101L, 70, 3);
            assertEquals("考试登记被拦截：补考次数已用完（最多 3 次），请联系培训管理员",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, 90, "考官"))).getMessage());
        }
    }

    @Test
    void 登记_守卫序_已结业时分数考官与已通过合并() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 1L, 9101L, "completed");
            examRepo.seed(1L, 9101L, 85, 1);
            // 已结业 → 先分数空、再考官空、最后已通过（顺序钉住）
            assertEquals("考试登记被拦截：请填写考试分数；请填写考官；该课程已通过考试，无需重复参加",
                    assertThrows(ServiceException.class, () -> service.record(examCmd(6101L, null, "  "))).getMessage());
        }
    }

    // ==================== ② 登记成功 ====================

    @Test
    void 登记_首考通过_裁决文案与落库() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 1L, 9101L, "completed");
            partnerRepo.seed(1L, "华信");
            courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型");
            assertEquals("考试已登记：华信 · 电气件产品线与选型 88 分，通过",
                    service.record(examCmd(6101L, 88, " 考官甲 ")));

            FePartnerExamRecord x = examRepo.selectByPartnerAndCourse(1L, 9101L).get(0);
            assertEquals(Long.valueOf(1L), x.getPartnerId());
            assertEquals(Long.valueOf(9101L), x.getCourseId());
            assertEquals(Long.valueOf(6101L), x.getEnrollmentId());
            assertEquals(Integer.valueOf(88), x.getScore());
            assertEquals(Integer.valueOf(1), x.getAttempt());
            assertEquals(PortalLearningCalc.formatDate(LocalDate.now()), x.getExamAt());
            assertEquals("考官甲", x.getExaminer(), "考官 trim");
            assertEquals(1, x.getVersion());
            assertEquals("0", x.getDelFlag());
        }
    }

    @Test
    void 登记_补考未通过_剩余机会与attempt累加() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 1L, 9101L, "completed");
            partnerRepo.seed(1L, "华信");
            courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型");
            examRepo.seed(1L, 9101L, 50, 1);
            assertEquals("考试已登记：华信 · 电气件产品线与选型 76 分，未通过（通过线 80 分，剩余 1 次机会）",
                    service.record(examCmd(6101L, 76, "考官")));
            List<FePartnerExamRecord> all = examRepo.selectByPartnerAndCourse(1L, 9101L);
            assertEquals(2, all.size());
            assertEquals(Integer.valueOf(2), all.get(1).getAttempt(), "attempt=既有数+1");
        }
    }

    @Test
    void 登记_伙伴课程名回退id() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(6101L, 99L, 9999L, "completed");
            // 不播种伙伴/课程 → 名称回退 id 字符串
            assertEquals("考试已登记：99 · 9999 80 分，通过",
                    service.record(examCmd(6101L, 80, "考官")));
        }
    }

    // ==================== ③ 列表分页 ====================

    @Test
    void 列表_分页归一与裁剪() {
        examRepo.seed(1L, 9101L, 85, 1);
        examRepo.seed(1L, 9102L, 70, 1);
        examRepo.seed(2L, 9101L, 90, 1);

        PageResult<FePartnerExamRecord> result = service.page(1, 10, null);
        assertEquals(3L, result.getTotal());

        FePartnerExamRecordQuery q = new FePartnerExamRecordQuery().setPartnerId(1L);
        assertEquals(2L, service.page(1, 10, q).getTotal());
        q.setCourseId(9101L);
        assertEquals(1L, service.page(1, 10, q).getTotal());

        service.page(0, 0, null);
        assertEquals(1, examRepo.lastPageNum);
        assertEquals(10, examRepo.lastPageSize);
        service.page(2, 9999, null);
        assertEquals(500, examRepo.lastPageSize);
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static PartnerExamRecordCmd examCmd(Long enrollmentId, Integer score, String examiner) {
        PartnerExamRecordCmd cmd = new PartnerExamRecordCmd();
        cmd.setEnrollmentId(enrollmentId);
        cmd.setScore(score);
        cmd.setExaminer(examiner);
        return cmd;
    }

    // ==================== fake 仓储 ====================

    private static final class FakeExamRepository implements FePartnerExamRecordRepository {
        private final Map<Long, FePartnerExamRecord> rows = new LinkedHashMap<>();
        private long idSeq = 7200L;
        int lastPageNum;
        int lastPageSize;

        void seed(Long partnerId, Long courseId, int score, int attempt) {
            FePartnerExamRecord x = new FePartnerExamRecord();
            x.setPartnerId(partnerId);
            x.setCourseId(courseId);
            x.setScore(score);
            x.setAttempt(attempt);
            x.setVersion(1);
            x.setDelFlag("0");
            insert(x);
        }

        private List<FePartnerExamRecord> alive() {
            return rows.values().stream().filter(x -> !"1".equals(x.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerExamRecord> selectPage(int pageNum, int pageSize, FePartnerExamRecordQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerExamRecord> list = alive().stream()
                    .filter(x -> query == null || query.getPartnerId() == null || query.getPartnerId().equals(x.getPartnerId()))
                    .filter(x -> query == null || query.getCourseId() == null || query.getCourseId().equals(x.getCourseId()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerExamRecord selectById(Long id) {
            FePartnerExamRecord x = rows.get(id);
            return x == null || "1".equals(x.getDelFlag()) ? null : x;
        }

        @Override
        public List<FePartnerExamRecord> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            return alive().stream()
                    .filter(x -> partnerId.equals(x.getPartnerId()) && courseId.equals(x.getCourseId()))
                    .collect(Collectors.toList());
        }

        @Override
        public List<FePartnerExamRecord> selectAlive() {
            return alive();
        }

        @Override
        public Long insert(FePartnerExamRecord entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerExamRecord entity) {
            throw new UnsupportedOperationException("考试测试不改记录");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("考试测试不删记录");
        }
    }

    /** 报名仓储 fake：登记仅用 selectById 取报名（须已结业） */
    private static final class FakeEnrollmentRepository implements FePartnerPortalEnrollmentRepository {
        private final Map<Long, FePartnerPortalEnrollment> rows = new LinkedHashMap<>();

        void seed(Long id, Long partnerId, Long courseId, String status) {
            FePartnerPortalEnrollment e = new FePartnerPortalEnrollment();
            e.setId(id);
            e.setPartnerId(partnerId);
            e.setCourseId(courseId);
            e.setStatus(status);
            e.setProgress(100);
            e.setVersion(1);
            e.setDelFlag("0");
            rows.put(id, e);
        }

        @Override
        public FePartnerPortalEnrollment selectById(Long id) {
            FePartnerPortalEnrollment e = rows.get(id);
            return e == null || "1".equals(e.getDelFlag()) ? null : e;
        }

        @Override
        public PageResult<FePartnerPortalEnrollment> selectPage(int pageNum, int pageSize, Long partnerId) {
            throw new UnsupportedOperationException("考试测试不使用报名分页");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            throw new UnsupportedOperationException("考试测试不按伙伴课程查报名");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAliveByPartner(Long partnerId) {
            throw new UnsupportedOperationException("考试测试不用 selectAliveByPartner");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAlive() {
            throw new UnsupportedOperationException("考试测试不用报名 selectAlive");
        }

        @Override
        public Long insert(FePartnerPortalEnrollment entity) {
            throw new UnsupportedOperationException("考试测试用 seed 播种报名");
        }

        @Override
        public int update(FePartnerPortalEnrollment entity) {
            throw new UnsupportedOperationException("考试测试不改报名");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("考试测试不删报名");
        }
    }

    /** 课程仓储 fake：裁决文案仅用 selectById 取课程名 */
    private static final class FakeCourseRepository implements FePartnerPortalCourseRepository {
        private final Map<Long, FePartnerPortalCourse> rows = new LinkedHashMap<>();

        void seed(Long id, String code, String title) {
            FePartnerPortalCourse c = new FePartnerPortalCourse();
            c.setId(id).setCode(code).setTitle(title).setVersion(1).setDelFlag("0");
            rows.put(id, c);
        }

        @Override
        public FePartnerPortalCourse selectById(Long id) {
            FePartnerPortalCourse c = rows.get(id);
            return c == null || "1".equals(c.getDelFlag()) ? null : c;
        }

        @Override
        public PageResult<FePartnerPortalCourse> selectPage(int pageNum, int pageSize) {
            throw new UnsupportedOperationException("考试测试不使用课程分页");
        }

        @Override
        public FePartnerPortalCourse selectByCode(String code) {
            throw new UnsupportedOperationException("考试测试不按 code 查课程");
        }

        @Override
        public List<FePartnerPortalCourse> selectAlive() {
            throw new UnsupportedOperationException("考试测试不用课程 selectAlive");
        }

        @Override
        public Long insert(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("考试测试不增课程");
        }

        @Override
        public int update(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("考试测试不改课程");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("考试测试不删课程");
        }
    }

    /** 主档仓储 fake：裁决文案仅用 selectById 取伙伴简称 */
    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void seed(Long id, String shortName) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setShortName(shortName);
            rows.put(id, p);
        }

        @Override
        public FePartner selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("考试测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("考试测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("考试测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("考试测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("考试测试不查信用代码");
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("考试测试不做 scope 收敛");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("考试测试不批量查主档");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("考试测试不按 scope 查主档");
        }
    }
}