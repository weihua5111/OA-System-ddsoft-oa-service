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
import org.flowengine.partner.application.cmd.PartnerPortalQualCmd;
import org.flowengine.partner.application.cmd.PartnerPortalQualResubmitCmd;
import org.flowengine.partner.application.service.impl.FePartnerPortalQualServiceImpl;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalQualRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 门户资质应用服务契约口径测试（契约 05 卷 §5.6 / 附录 A.100.14，真源 demo/portal.ts）。
 * 20261116-chenweihua：钉住提交守卫序（门户准入 qualified + 校验外壳 + 同名审核中不重复）、缺省值与 trim、
 * 有效期须晚于今天、仅审核中算重复、驳回重提守卫序与校验外壳、重提清空 reviewNote、乐观锁冲突、列表身份裁剪与分页归一。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPortalQualServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    private final FakeQualRepository qualRepo = new FakeQualRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerPortalQualServiceImpl service =
            new FePartnerPortalQualServiceImpl(qualRepo, partnerRepo);

    // ==================== ① 提交 ====================

    @Test
    void 提交_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("资质信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class,
                            () -> service.create(qualCmd(null, "ISO9001", "NO1", daysFromNow(30), "a.pdf"))).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class,
                            () -> service.create(qualCmd(999999L, "ISO9001", "NO1", daysFromNow(30), "a.pdf"))).getMessage());

            Long potential = partnerRepo.seed(ME, MY_DEPT, "potential", "channel");
            assertEquals(PORTAL_GATE_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.create(qualCmd(potential, "ISO9001", "NO1", daysFromNow(30), "a.pdf"))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            assertEquals("资质提交被拦截：请填写资质名称；请填写证照编号；请上传资质附件；资质有效期必须晚于今天，过期证照不能提交",
                    assertThrows(ServiceException.class,
                            () -> service.create(qualCmd(partnerId, " ", " ", daysFromNow(-1), " "))).getMessage());

            Long id = service.create(qualCmd(partnerId, " ISO9001 ", " NO1 ", daysFromNow(30), " a.pdf "));
            FePartnerPortalQual q = qualRepo.selectById(id);
            assertEquals("pending", q.getStatus());
            assertEquals("ISO9001", q.getName(), "name trim");
            assertEquals("NO1", q.getQualNo(), "qualNo trim");
            assertEquals("a.pdf", q.getFileName(), "fileName trim");
            assertEquals(daysFromNow(30), q.getValidTo());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), q.getSubmittedAt());
            assertEquals(partnerId, q.getPartnerId());
            assertNull(q.getReviewedBy());
            assertNull(q.getReviewNote());
            assertEquals(1, q.getVersion());
        }
    }

    @Test
    void 提交_同名审核中不重复() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            service.create(qualCmd(partnerId, "ISO9001", "NO1", daysFromNow(30), "a.pdf"));
            assertEquals("「ISO9001」已有审核中的提交，请勿重复提交",
                    assertThrows(ServiceException.class,
                            () -> service.create(qualCmd(partnerId, "ISO9001", "NO2", daysFromNow(60), "b.pdf"))).getMessage());
        }
    }

    @Test
    void 提交_仅审核中算重复_已通过可再交() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            seedQual(partnerId, "ISO9001", "approved", null);
            Long id = service.create(qualCmd(partnerId, "ISO9001", "NO2", daysFromNow(30), "b.pdf"));
            assertNotNull(id, "已通过的同名资质不阻断新提交");
        }
    }

    @Test
    void 提交_有效期须晚于今天() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            assertEquals("资质提交被拦截：资质有效期必须晚于今天，过期证照不能提交",
                    assertThrows(ServiceException.class,
                            () -> service.create(qualCmd(partnerId, "ISO9001", "NO1", daysFromNow(0), "a.pdf"))).getMessage());
            Long id = service.create(qualCmd(partnerId, "ISO9001", "NO1", daysFromNow(1), "a.pdf"));
            assertNotNull(id, "明天到期可提交");
        }
    }

    // ==================== ② 驳回重提 ====================

    @Test
    void 重提_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("资质 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.resubmit(null, resubmitCmd("NO1", daysFromNow(30), "a.pdf"))).getMessage());
            assertEquals("资质不存在",
                    assertThrows(ServiceException.class,
                            () -> service.resubmit(999999L, resubmitCmd("NO1", daysFromNow(30), "a.pdf"))).getMessage());
            Long pending = seedQual(1L, "ISO9001", "pending", null);
            assertEquals("只有被驳回的资质可以重新提交",
                    assertThrows(ServiceException.class,
                            () -> service.resubmit(pending, resubmitCmd("NO1", daysFromNow(30), "a.pdf"))).getMessage());
            Long rejected = seedQual(1L, "ISO9002", "rejected", "意见");
            assertEquals("重提信息不能为空",
                    assertThrows(ServiceException.class, () -> service.resubmit(rejected, null)).getMessage());
        }
    }

    @Test
    void 重提_校验外壳与清空审核意见() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long rejected = seedQual(1L, "ISO9001", "rejected", "证照模糊");
            assertEquals("重新提交被拦截：请填写证照编号；请上传资质附件；资质有效期必须晚于今天，过期证照不能提交",
                    assertThrows(ServiceException.class,
                            () -> service.resubmit(rejected, resubmitCmd(" ", daysFromNow(-1), " "))).getMessage());

            String msg = service.resubmit(rejected, resubmitCmd(" NO2 ", daysFromNow(60), " b.pdf "));
            FePartnerPortalQual q = qualRepo.selectById(rejected);
            assertEquals("pending", q.getStatus());
            assertEquals("NO2", q.getQualNo());
            assertEquals("b.pdf", q.getFileName());
            assertEquals(daysFromNow(60), q.getValidTo());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), q.getSubmittedAt());
            assertNull(q.getReviewNote(), "重提清空审核意见");
            assertEquals("ISO9001", q.getName(), "name 沿用原资质");
            assertEquals("「ISO9001」已重新提交审核", msg);
        }
    }

    @Test
    void 重提_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long rejected = seedQual(1L, "ISO9001", "rejected", "意见");
            qualRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.resubmit(rejected, resubmitCmd("NO2", daysFromNow(60), "b.pdf"))).getMessage());
        }
    }

    // ==================== ③ 列表身份裁剪与分页 ====================

    @Test
    void 列表_身份裁剪与分页归一() {
        Long pa = 1L;
        Long pb = 2L;
        seedQual(pa, "A", "pending", null);
        seedQual(pa, "B", "approved", null);
        seedQual(pb, "C", "pending", null);

        PageResult<FePartnerPortalQual> mine = service.page(1, 10, pa);
        assertEquals(2L, mine.getTotal(), "只看到自己伙伴的资质");
        assertTrue(mine.getRows().stream().allMatch(q -> pa.equals(q.getPartnerId())));

        service.page(0, 0, null);
        assertEquals(1, qualRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, qualRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999, null);
        assertEquals(2, qualRepo.lastPageNum);
        assertEquals(500, qualRepo.lastPageSize, "pageSize 上限 500");
        assertEquals(3L, service.page(1, 10, null).getTotal(), "partnerId 空不裁剪");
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

    private static PartnerPortalQualCmd qualCmd(Long partnerId, String name, String qualNo, String validTo, String fileName) {
        PartnerPortalQualCmd cmd = new PartnerPortalQualCmd();
        cmd.setPartnerId(partnerId);
        cmd.setName(name);
        cmd.setQualNo(qualNo);
        cmd.setValidTo(validTo);
        cmd.setFileName(fileName);
        return cmd;
    }

    private static PartnerPortalQualResubmitCmd resubmitCmd(String qualNo, String validTo, String fileName) {
        PartnerPortalQualResubmitCmd cmd = new PartnerPortalQualResubmitCmd();
        cmd.setQualNo(qualNo);
        cmd.setValidTo(validTo);
        cmd.setFileName(fileName);
        return cmd;
    }

    private static String daysFromNow(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().plusDays(days));
    }

    private Long seedQual(Long partnerId, String name, String status, String reviewNote) {
        FePartnerPortalQual q = new FePartnerPortalQual();
        q.setPartnerId(partnerId);
        q.setName(name);
        q.setQualNo("NO-" + name);
        q.setValidTo(daysFromNow(30));
        q.setStatus(status);
        q.setSubmittedAt(daysFromNow(-1));
        q.setFileName("seed.pdf");
        q.setReviewNote(reviewNote);
        q.setVersion(1);
        q.setDelFlag("0");
        return qualRepo.insert(q);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeQualRepository implements FePartnerPortalQualRepository {
        private final Map<Long, FePartnerPortalQual> rows = new LinkedHashMap<>();
        private long idSeq = 6200L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;
        Long lastPartnerId;

        private List<FePartnerPortalQual> alive() {
            return rows.values().stream().filter(q -> !"1".equals(q.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalQual> selectPage(int pageNum, int pageSize, Long partnerId) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            lastPartnerId = partnerId;
            List<FePartnerPortalQual> list = alive().stream()
                    .filter(q -> partnerId == null || partnerId.equals(q.getPartnerId()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerPortalQual selectById(Long id) {
            FePartnerPortalQual stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public List<FePartnerPortalQual> selectByPartner(Long partnerId) {
            return alive().stream()
                    .filter(q -> partnerId.equals(q.getPartnerId()))
                    .map(FakeQualRepository::copy)
                    .collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerPortalQual entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalQual entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPortalQual stored = rows.get(entity.getId());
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
                FePartnerPortalQual q = rows.get(id);
                if (q != null && !"1".equals(q.getDelFlag())) {
                    q.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerPortalQual copy(FePartnerPortalQual s) {
            FePartnerPortalQual d = new FePartnerPortalQual();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setName(s.getName());
            d.setQualNo(s.getQualNo());
            d.setValidTo(s.getValidTo());
            d.setStatus(s.getStatus());
            d.setSubmittedAt(s.getSubmittedAt());
            d.setFileName(s.getFileName());
            d.setReviewedBy(s.getReviewedBy());
            d.setReviewNote(s.getReviewNote());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    /** 主档仓储 fake：资质仅用 selectById 校验伙伴存在 + qualified 门户闸 */
    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5200L;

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
            throw new UnsupportedOperationException("资质测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("资质测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("资质测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("资质测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("资质测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("资质测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("资质测试不批量查主档");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("资质测试不做归属收敛");
        }
    }
}