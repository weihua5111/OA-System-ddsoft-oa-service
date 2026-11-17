package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.flowengine.partner.application.cmd.PartnerTrainingPlanCmd;
import org.flowengine.partner.application.service.impl.FePartnerTrainingPlanServiceImpl;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerTrainingPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 培训计划应用服务契约口径测试（契约 05 卷 §5.5 / 附录 A.100.12，真源 demo/training.ts）。
 * 20261116-chenweihua：钉住创建守卫序与缺省值、活跃计划重复拦截、状态机三动作守卫与文案、
 * 完成计划跨域结业门禁（未报名/学习中/报名过期点名）、派生逾期填充、乐观锁冲突、分页归一。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerTrainingPlanServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakePlanRepository planRepo = new FakePlanRepository();
    private final FakeEnrollmentRepository enrollmentRepo = new FakeEnrollmentRepository();
    private final FakeCourseRepository courseRepo = new FakeCourseRepository();
    private final FePartnerTrainingPlanServiceImpl service =
            new FePartnerTrainingPlanServiceImpl(planRepo, enrollmentRepo, courseRepo);

    // ==================== ① 创建 ====================

    @Test
    void 创建_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("培训计划信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("培训计划创建被拦截：请选择伙伴；请选择课程；请填写负责人；请选择目标完成日期",
                    assertThrows(ServiceException.class, () -> service.create(planCmd(null, null, "  ", null))).getMessage());

            Long id = service.create(planCmd(1L, 9101L, "渠道部·孙涛", daysAhead(30)));
            FePartnerTrainingPlan p = planRepo.selectById(id);
            assertEquals("planned", p.getStatus());
            assertEquals(PortalLearningCalc.formatDate(LocalDate.now()), p.getCreatedAt());
            assertEquals("渠道部·孙涛", p.getOwner());
            assertEquals(Long.valueOf(1L), p.getPartnerId());
            assertEquals(Long.valueOf(9101L), p.getCourseId());
            assertNull(p.getCompletedAt());
            assertEquals(1, p.getVersion());
            assertTrue(p.getPlanNo().startsWith("TP-" + LocalDate.now().getYear() + "-"), "计划编号前缀+年份+雪花");
        }
    }

    @Test
    void 创建_目标日期早于今天拦截() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("培训计划创建被拦截：目标日期不能早于今天",
                    assertThrows(ServiceException.class,
                            () -> service.create(planCmd(1L, 9101L, "孙涛", daysAgo(1)))).getMessage());
        }
    }

    @Test
    void 创建_活跃计划重复拦截() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long activeId = seedPlan(1L, 9101L, "in_progress", daysAhead(20));
            FePartnerTrainingPlan active = planRepo.selectById(activeId);
            assertEquals("培训计划创建被拦截：该伙伴此课程已有活跃计划 " + active.getPlanNo() + "，请勿重复创建",
                    assertThrows(ServiceException.class,
                            () -> service.create(planCmd(1L, 9101L, "孙涛", daysAhead(30)))).getMessage());
            // 已完成计划不阻断新建
            seedPlan(2L, 9102L, "completed", daysAgo(5));
            assertNotNull(service.create(planCmd(2L, 9102L, "孙涛", daysAhead(30))));
        }
    }

    // ==================== ② 启动 ====================

    @Test
    void 启动_守卫与文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("计划 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.start(null)).getMessage());
            assertEquals("培训计划不存在",
                    assertThrows(ServiceException.class, () -> service.start(999999L)).getMessage());
            Long completed = seedPlan(1L, 9101L, "completed", daysAgo(5));
            assertEquals("只有待启动的计划可以启动",
                    assertThrows(ServiceException.class, () -> service.start(completed)).getMessage());

            Long planned = seedPlan(1L, 9103L, "planned", daysAhead(20));
            FePartnerTrainingPlan p = planRepo.selectById(planned);
            assertEquals("计划 " + p.getPlanNo() + " 已启动，请跟进伙伴学习进度", service.start(planned));
            assertEquals("in_progress", planRepo.selectById(planned).getStatus());
        }
    }

    // ==================== ③ 完成（跨域门禁） ====================

    @Test
    void 完成_状态守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long completed = seedPlan(1L, 9101L, "completed", daysAgo(5));
            assertEquals("只有进行中的计划可以完成",
                    assertThrows(ServiceException.class, () -> service.complete(completed)).getMessage());
            Long cancelled = seedPlan(1L, 9102L, "cancelled", daysAgo(5));
            assertEquals("只有进行中的计划可以完成",
                    assertThrows(ServiceException.class, () -> service.complete(cancelled)).getMessage());
        }
    }

    @Test
    void 完成_未结业点名当前学习状态() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型");
            Long p1 = seedPlan(1L, 9101L, "in_progress", daysAhead(20));
            assertEquals("「电气件产品线与选型」尚未结业（当前：未报名），请先完成学习再关闭计划",
                    assertThrows(ServiceException.class, () -> service.complete(p1)).getMessage());

            enrollmentRepo.seed(2L, 9101L, "enrolled", 40, daysAgo(1), null);
            Long p2 = seedPlan(2L, 9101L, "in_progress", daysAhead(20));
            assertEquals("「电气件产品线与选型」尚未结业（当前：学习 40%），请先完成学习再关闭计划",
                    assertThrows(ServiceException.class, () -> service.complete(p2)).getMessage());

            enrollmentRepo.seed(3L, 9101L, "enrolled", 25, daysAgo(120), null);
            Long p3 = seedPlan(3L, 9101L, "planned", daysAhead(20));
            assertEquals("「电气件产品线与选型」尚未结业（当前：报名过期），请先完成学习再关闭计划",
                    assertThrows(ServiceException.class, () -> service.complete(p3)).getMessage());
        }
    }

    @Test
    void 完成_须结业_成功文案与证书() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            enrollmentRepo.seed(1L, 9101L, "completed", 100, daysAgo(10), "CERT-PRD-101-2026-0001");
            Long id = seedPlan(1L, 9101L, "in_progress", daysAhead(20));
            FePartnerTrainingPlan p = planRepo.selectById(id);
            assertEquals("计划 " + p.getPlanNo() + " 已完成，结业证书 CERT-PRD-101-2026-0001", service.complete(id));
            FePartnerTrainingPlan done = planRepo.selectById(id);
            assertEquals("completed", done.getStatus());
            assertEquals(PortalLearningCalc.formatDate(LocalDate.now()), done.getCompletedAt());

            // 证书为空回退 —
            enrollmentRepo.seed(2L, 9102L, "completed", 100, daysAgo(10), null);
            Long id2 = seedPlan(2L, 9102L, "planned", daysAhead(20));
            assertTrue(service.complete(id2).endsWith("结业证书 —"));
        }
    }

    // ==================== ④ 取消 ====================

    @Test
    void 取消_守卫与原因必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long completed = seedPlan(1L, 9101L, "completed", daysAgo(5));
            assertEquals("只有未完成的计划可以取消",
                    assertThrows(ServiceException.class, () -> service.cancel(completed, "原因")).getMessage());
            Long planned = seedPlan(1L, 9103L, "planned", daysAhead(20));
            assertEquals("请填写取消原因，便于追溯",
                    assertThrows(ServiceException.class, () -> service.cancel(planned, "  ")).getMessage());

            FePartnerTrainingPlan p = planRepo.selectById(planned);
            assertEquals("计划 " + p.getPlanNo() + " 已取消", service.cancel(planned, "伙伴业务调整"));
            FePartnerTrainingPlan cancelled = planRepo.selectById(planned);
            assertEquals("cancelled", cancelled.getStatus());
            assertEquals("取消原因：伙伴业务调整", cancelled.getNote());
        }
    }

    // ==================== ⑤ 列表派生与分页 / 乐观锁 ====================

    @Test
    void 列表_派生逾期与分页归一() {
        Long overdue = seedPlan(1L, 9101L, "in_progress", daysAgo(10));
        Long future = seedPlan(1L, 9103L, "planned", daysAhead(10));
        seedPlan(2L, 9101L, "completed", daysAgo(20));

        PageResult<FePartnerTrainingPlan> result = service.page(1, 10, null);
        assertEquals(3L, result.getTotal());
        FePartnerTrainingPlan od = result.getRows().stream().filter(p -> p.getId().equals(overdue)).findFirst().orElseThrow();
        assertTrue(od.getIsPlanOverdue());
        assertEquals(Integer.valueOf(10), od.getPlanOverdueDays());
        FePartnerTrainingPlan ft = result.getRows().stream().filter(p -> p.getId().equals(future)).findFirst().orElseThrow();
        assertFalse(ft.getIsPlanOverdue());
        assertEquals(Integer.valueOf(0), ft.getPlanOverdueDays());

        FePartnerTrainingPlanQuery q = new FePartnerTrainingPlanQuery().setOverdue(true);
        assertEquals(1L, service.page(1, 10, q).getTotal(), "overdue 筛选仅逾期计划");

        service.page(0, 0, null);
        assertEquals(1, planRepo.lastPageNum);
        assertEquals(10, planRepo.lastPageSize);
        service.page(2, 9999, null);
        assertEquals(500, planRepo.lastPageSize);
    }

    @Test
    void 动作_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedPlan(1L, 9101L, "planned", daysAhead(20));
            planRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.start(id)).getMessage());
        }
    }

    // ==================== 测试辅助 ====================

    private static void assertNotNull(Object value) {
        org.junit.jupiter.api.Assertions.assertNotNull(value);
    }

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

    private static PartnerTrainingPlanCmd planCmd(Long partnerId, Long courseId, String owner, String targetDate) {
        PartnerTrainingPlanCmd cmd = new PartnerTrainingPlanCmd();
        cmd.setPartnerId(partnerId);
        cmd.setCourseId(courseId);
        cmd.setOwner(owner);
        cmd.setTargetDate(targetDate);
        return cmd;
    }

    private static String daysAgo(long days) {
        return PortalLearningCalc.formatDate(LocalDate.now().minusDays(days));
    }

    private static String daysAhead(long days) {
        return PortalLearningCalc.formatDate(LocalDate.now().plusDays(days));
    }

    private Long seedPlan(Long partnerId, Long courseId, String status, String targetDate) {
        FePartnerTrainingPlan p = new FePartnerTrainingPlan();
        p.setPlanNo("TP-2026-" + (planRepo.idSeq + 1));
        p.setPartnerId(partnerId);
        p.setCourseId(courseId);
        p.setOwner("孙涛");
        p.setTargetDate(targetDate);
        p.setStatus(status);
        p.setCreatedAt(daysAgo(1));
        p.setVersion(1);
        p.setDelFlag("0");
        return planRepo.insert(p);
    }

    // ==================== fake 仓储 ====================

    private static final class FakePlanRepository implements FePartnerTrainingPlanRepository {
        private final Map<Long, FePartnerTrainingPlan> rows = new LinkedHashMap<>();
        private long idSeq = 7100L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerTrainingPlan> alive() {
            return rows.values().stream().filter(p -> !"1".equals(p.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerTrainingPlan> selectPage(int pageNum, int pageSize, FePartnerTrainingPlanQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerTrainingPlan> list = alive().stream()
                    .filter(p -> query == null || query.getPartnerId() == null || query.getPartnerId().equals(p.getPartnerId()))
                    .filter(p -> query == null || query.getCourseId() == null || query.getCourseId().equals(p.getCourseId()))
                    .filter(p -> query == null || !Boolean.TRUE.equals(query.getOverdue())
                            || (("planned".equals(p.getStatus()) || "in_progress".equals(p.getStatus()))
                            && PortalLearningCalc.daysSince(p.getTargetDate(), LocalDate.now()) > 0))
                    .filter(p -> query == null || Boolean.TRUE.equals(query.getOverdue())
                            || query.getStatus() == null || query.getStatus().equals(p.getStatus()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerTrainingPlan selectById(Long id) {
            FePartnerTrainingPlan stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public List<FePartnerTrainingPlan> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            return alive().stream()
                    .filter(p -> partnerId.equals(p.getPartnerId()) && courseId.equals(p.getCourseId()))
                    .map(FakePlanRepository::copy).collect(Collectors.toList());
        }

        @Override
        public List<FePartnerTrainingPlan> selectAlive() {
            return alive().stream().map(FakePlanRepository::copy).collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerTrainingPlan entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerTrainingPlan entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerTrainingPlan stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerTrainingPlan p = rows.get(id);
                if (p != null && !"1".equals(p.getDelFlag())) {
                    p.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerTrainingPlan copy(FePartnerTrainingPlan s) {
            FePartnerTrainingPlan d = new FePartnerTrainingPlan();
            d.setId(s.getId());
            d.setPlanNo(s.getPlanNo());
            d.setPartnerId(s.getPartnerId());
            d.setCourseId(s.getCourseId());
            d.setOwner(s.getOwner());
            d.setTargetDate(s.getTargetDate());
            d.setStatus(s.getStatus());
            d.setCreatedAt(s.getCreatedAt());
            d.setCompletedAt(s.getCompletedAt());
            d.setNote(s.getNote());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    /** 报名仓储 fake：完成计划门禁仅用 selectByPartnerAndCourse */
    private static final class FakeEnrollmentRepository implements FePartnerPortalEnrollmentRepository {
        private final Map<Long, FePartnerPortalEnrollment> rows = new LinkedHashMap<>();
        private long idSeq = 6100L;

        void seed(Long partnerId, Long courseId, String status, int progress, String enrolledAt, String certNo) {
            FePartnerPortalEnrollment e = new FePartnerPortalEnrollment();
            e.setId(++idSeq);
            e.setPartnerId(partnerId);
            e.setCourseId(courseId);
            e.setStatus(status);
            e.setProgress(progress);
            e.setEnrolledAt(enrolledAt);
            e.setCertNo(certNo);
            e.setVersion(1);
            e.setDelFlag("0");
            rows.put(e.getId(), e);
        }

        @Override
        public List<FePartnerPortalEnrollment> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            return rows.values().stream()
                    .filter(e -> !"1".equals(e.getDelFlag()) && partnerId.equals(e.getPartnerId()) && courseId.equals(e.getCourseId()))
                    .collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalEnrollment> selectPage(int pageNum, int pageSize, Long partnerId) {
            throw new UnsupportedOperationException("计划测试不使用报名分页");
        }

        @Override
        public FePartnerPortalEnrollment selectById(Long id) {
            throw new UnsupportedOperationException("计划测试不按 id 查报名");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAliveByPartner(Long partnerId) {
            throw new UnsupportedOperationException("计划测试不用 selectAliveByPartner");
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAlive() {
            throw new UnsupportedOperationException("计划测试不用 selectAlive");
        }

        @Override
        public Long insert(FePartnerPortalEnrollment entity) {
            throw new UnsupportedOperationException("计划测试用 seed 播种报名");
        }

        @Override
        public int update(FePartnerPortalEnrollment entity) {
            throw new UnsupportedOperationException("计划测试不改报名");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("计划测试不删报名");
        }
    }

    /** 课程仓储 fake：完成计划文案仅用 selectById 取课程名 */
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
            throw new UnsupportedOperationException("计划测试不使用课程分页");
        }

        @Override
        public FePartnerPortalCourse selectByCode(String code) {
            throw new UnsupportedOperationException("计划测试不按 code 查课程");
        }

        @Override
        public List<FePartnerPortalCourse> selectAlive() {
            throw new UnsupportedOperationException("计划测试不用课程 selectAlive");
        }

        @Override
        public Long insert(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("计划测试不增课程");
        }

        @Override
        public int update(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("计划测试不改课程");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("计划测试不删课程");
        }
    }
}