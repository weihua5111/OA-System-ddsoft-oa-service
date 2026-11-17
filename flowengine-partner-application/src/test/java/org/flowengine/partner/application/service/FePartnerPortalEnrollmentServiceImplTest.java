package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import org.flowengine.partner.application.cmd.PartnerPortalEnrollmentCmd;
import org.flowengine.partner.application.service.impl.FePartnerPortalEnrollmentServiceImpl;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 课程报名应用服务契约口径测试（契约 05 卷 §5.6 / 附录 A.100.14，真源 demo/portal.ts）。
 * 20261116-chenweihua：钉住报名守卫序与缺省值、过期记录不算重复、推进守卫序、过期惰性置 expired、
 * 进度 +25 累加文案、满 100 自动结业颁证（certNo/certValidTo）、乐观锁冲突、列表身份裁剪与分页归一。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPortalEnrollmentServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakeEnrollmentRepository enrollmentRepo = new FakeEnrollmentRepository();
    private final FakeCourseRepository courseRepo = new FakeCourseRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerPortalEnrollmentServiceImpl service =
            new FePartnerPortalEnrollmentServiceImpl(enrollmentRepo, courseRepo, partnerRepo);

    // ==================== ① 报名 ====================

    @Test
    void 报名_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("报名信息不能为空",
                    assertThrows(ServiceException.class, () -> service.enroll(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.enroll(enrollCmd(null, 9101L))).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.enroll(enrollCmd(999999L, 9101L))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型", "产品", 4, true);
            assertEquals("课程不存在",
                    assertThrows(ServiceException.class, () -> service.enroll(enrollCmd(partnerId, 999999L))).getMessage());
            assertEquals("课程不存在",
                    assertThrows(ServiceException.class, () -> service.enroll(enrollCmd(partnerId, null))).getMessage());

            Long id = service.enroll(enrollCmd(partnerId, 9101L));
            FePartnerPortalEnrollment e = enrollmentRepo.selectById(id);
            assertEquals("enrolled", e.getStatus());
            assertEquals(Integer.valueOf(0), e.getProgress());
            assertEquals(PortalLearningCalc.formatDate(LocalDate.now()), e.getEnrolledAt());
            assertEquals(partnerId, e.getPartnerId());
            assertEquals(Long.valueOf(9101L), e.getCourseId());
            assertNull(e.getCompletedAt());
            assertNull(e.getCertNo());
            assertNull(e.getCertValidTo());
            assertEquals(1, e.getVersion());

            assertEquals("该课程已在学习中，请勿重复报名",
                    assertThrows(ServiceException.class, () -> service.enroll(enrollCmd(partnerId, 9101L))).getMessage());
        }
    }

    @Test
    void 报名_过期记录不算重复可重报() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            courseRepo.seed(9104L, "IMP-301", "联合交付实施方法论", "实施", 8, false);
            // 既有学习中但已过期（报名超 90 天）→ 不算重复
            seedEnrollment(partnerId, 9104L, "enrolled", 25, daysAgo(120));
            Long id = service.enroll(enrollCmd(partnerId, 9104L));
            assertNotNull(id, "过期记录不阻断重新报名");
            assertEquals("enrolled", enrollmentRepo.selectById(id).getStatus());
        }
    }

    // ==================== ② 学习推进 ====================

    @Test
    void 推进_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("报名 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.progress(null)).getMessage());
            assertEquals("报名记录不存在",
                    assertThrows(ServiceException.class, () -> service.progress(999999L)).getMessage());
            Long completed = seedEnrollment(1L, 9101L, "completed", 100, daysAgo(10));
            assertEquals("只有学习中的课程可以推进进度",
                    assertThrows(ServiceException.class, () -> service.progress(completed)).getMessage());
        }
    }

    @Test
    void 推进_过期惰性置expired并拦截() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedEnrollment(1L, 9101L, "enrolled", 25, daysAgo(120));
            assertEquals("学习已过期，请重新报名",
                    assertThrows(ServiceException.class, () -> service.progress(id)).getMessage());
            assertEquals("expired", enrollmentRepo.selectById(id).getStatus(), "过期状态已落库");
        }
    }

    @Test
    void 推进_进度累加与文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型", "产品", 4, true);
            Long id = seedEnrollment(1L, 9101L, "enrolled", 0, daysAgo(1));
            assertEquals("学习进度 25%", service.progress(id));
            assertEquals(Integer.valueOf(25), enrollmentRepo.selectById(id).getProgress());
            assertEquals("学习进度 50%", service.progress(id));
            assertEquals("学习进度 75%", service.progress(id));
            assertEquals("enrolled", enrollmentRepo.selectById(id).getStatus(), "未满 100 不结业");
        }
    }

    @Test
    void 推进_满100自动结业颁证() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            courseRepo.seed(9101L, "PRD-101", "电气件产品线与选型", "产品", 4, true);
            Long id = seedEnrollment(1L, 9101L, "enrolled", 75, daysAgo(1));
            String msg = service.progress(id);
            FePartnerPortalEnrollment e = enrollmentRepo.selectById(id);
            assertEquals("completed", e.getStatus());
            assertEquals(Integer.valueOf(100), e.getProgress());
            assertEquals(PortalLearningCalc.formatDate(LocalDate.now()), e.getCompletedAt());
            assertTrue(e.getCertNo().startsWith("CERT-PRD-101-" + LocalDate.now().getYear() + "-"),
                    "证书编号前缀+课程code+年份+雪花");
            assertEquals(PortalLearningCalc.formatDate(LocalDate.now().plusDays(365)), e.getCertValidTo());
            assertEquals("「电气件产品线与选型」已结业，证书 " + e.getCertNo() + " 已颁发", msg);
        }
    }

    @Test
    void 推进_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedEnrollment(1L, 9101L, "enrolled", 0, daysAgo(1));
            enrollmentRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.progress(id)).getMessage());
        }
    }

    // ==================== ③ 列表身份裁剪与分页 ====================

    @Test
    void 列表_身份裁剪与分页归一() {
        Long pa = 1L;
        Long pb = 2L;
        seedEnrollment(pa, 9101L, "enrolled", 0, daysAgo(1));
        seedEnrollment(pa, 9103L, "completed", 100, daysAgo(20));
        seedEnrollment(pb, 9101L, "enrolled", 0, daysAgo(1));

        PageResult<FePartnerPortalEnrollment> mine = service.page(1, 10, pa);
        assertEquals(2L, mine.getTotal(), "只看到自己伙伴的报名");
        assertTrue(mine.getRows().stream().allMatch(e -> pa.equals(e.getPartnerId())));

        service.page(0, 0, null);
        assertEquals(1, enrollmentRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, enrollmentRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999, null);
        assertEquals(2, enrollmentRepo.lastPageNum);
        assertEquals(500, enrollmentRepo.lastPageSize, "pageSize 上限 500");
        PageResult<FePartnerPortalEnrollment> all = service.page(1, 10, null);
        assertEquals(3L, all.getTotal(), "partnerId 空不裁剪");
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

    private static PartnerPortalEnrollmentCmd enrollCmd(Long partnerId, Long courseId) {
        PartnerPortalEnrollmentCmd cmd = new PartnerPortalEnrollmentCmd();
        cmd.setPartnerId(partnerId);
        cmd.setCourseId(courseId);
        return cmd;
    }

    private static String daysAgo(long days) {
        return PortalLearningCalc.formatDate(LocalDate.now().minusDays(days));
    }

    private Long seedEnrollment(Long partnerId, Long courseId, String status, int progress, String enrolledAt) {
        FePartnerPortalEnrollment e = new FePartnerPortalEnrollment();
        e.setPartnerId(partnerId);
        e.setCourseId(courseId);
        e.setStatus(status);
        e.setProgress(progress);
        e.setEnrolledAt(enrolledAt);
        e.setVersion(1);
        e.setDelFlag("0");
        return enrollmentRepo.insert(e);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeEnrollmentRepository implements FePartnerPortalEnrollmentRepository {
        private final Map<Long, FePartnerPortalEnrollment> rows = new LinkedHashMap<>();
        private long idSeq = 6100L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;
        Long lastPartnerId;

        private List<FePartnerPortalEnrollment> alive() {
            return rows.values().stream().filter(e -> !"1".equals(e.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalEnrollment> selectPage(int pageNum, int pageSize, Long partnerId) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            lastPartnerId = partnerId;
            List<FePartnerPortalEnrollment> list = alive().stream()
                    .filter(e -> partnerId == null || partnerId.equals(e.getPartnerId()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerPortalEnrollment selectById(Long id) {
            FePartnerPortalEnrollment stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public List<FePartnerPortalEnrollment> selectByPartnerAndCourse(Long partnerId, Long courseId) {
            return alive().stream()
                    .filter(e -> partnerId.equals(e.getPartnerId()) && courseId.equals(e.getCourseId()))
                    .map(FakeEnrollmentRepository::copy)
                    .collect(Collectors.toList());
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAliveByPartner(Long partnerId) {
            return alive().stream()
                    .filter(e -> partnerId.equals(e.getPartnerId()))
                    .map(FakeEnrollmentRepository::copy)
                    .collect(Collectors.toList());
        }

        @Override
        public List<FePartnerPortalEnrollment> selectAlive() {
            return alive().stream().map(FakeEnrollmentRepository::copy).collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerPortalEnrollment entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalEnrollment entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPortalEnrollment stored = rows.get(entity.getId());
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
                FePartnerPortalEnrollment e = rows.get(id);
                if (e != null && !"1".equals(e.getDelFlag())) {
                    e.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerPortalEnrollment copy(FePartnerPortalEnrollment s) {
            FePartnerPortalEnrollment d = new FePartnerPortalEnrollment();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setCourseId(s.getCourseId());
            d.setStatus(s.getStatus());
            d.setProgress(s.getProgress());
            d.setEnrolledAt(s.getEnrolledAt());
            d.setCompletedAt(s.getCompletedAt());
            d.setCertNo(s.getCertNo());
            d.setCertValidTo(s.getCertValidTo());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeCourseRepository implements FePartnerPortalCourseRepository {
        private final Map<Long, FePartnerPortalCourse> rows = new LinkedHashMap<>();

        void seed(Long id, String code, String title, String category, int hours, boolean required) {
            FePartnerPortalCourse c = new FePartnerPortalCourse();
            c.setId(id).setCode(code).setTitle(title).setCategory(category)
                    .setHours(hours).setRequired(required).setVersion(1).setDelFlag("0");
            rows.put(id, c);
        }

        @Override
        public PageResult<FePartnerPortalCourse> selectPage(int pageNum, int pageSize) {
            throw new UnsupportedOperationException("报名测试不使用课程分页");
        }

        @Override
        public FePartnerPortalCourse selectById(Long id) {
            FePartnerPortalCourse c = rows.get(id);
            return c == null || "1".equals(c.getDelFlag()) ? null : c;
        }

        @Override
        public FePartnerPortalCourse selectByCode(String code) {
            return rows.values().stream().filter(c -> code.equals(c.getCode())).findFirst().orElse(null);
        }

        @Override
        public List<FePartnerPortalCourse> selectAlive() {
            return rows.values().stream().filter(c -> !"1".equals(c.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerPortalCourse entity) {
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalCourse entity) {
            throw new UnsupportedOperationException("报名测试不改课程");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("报名测试不删课程");
        }
    }

    /** 主档仓储 fake：报名仅用 selectById 校验伙伴存在 */
    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5100L;

        Long seed(Long ownerId, Long deptId, String status, String roles) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus(status);
            p.setRoles(roles);
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            FePartner d = new FePartner();
            d.setId(stored.getId());
            d.setName(stored.getName());
            d.setOwnerId(stored.getOwnerId());
            d.setDeptId(stored.getDeptId());
            d.setStatus(stored.getStatus());
            d.setRoles(stored.getRoles());
            d.setVersion(stored.getVersion());
            d.setDelFlag(stored.getDelFlag());
            return d;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("报名测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("报名测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("报名测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("报名测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("报名测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("报名测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("报名测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("报名测试不按归属查伙伴");
        }
    }
}
