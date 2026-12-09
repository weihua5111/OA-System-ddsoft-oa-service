package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesCmd;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesHandleCmd;
import org.flowengine.partner.application.service.impl.FePartnerPortalAfterSalesServiceImpl;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalAfterSales;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalAfterSalesRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 门户售后应用服务契约口径测试（真源 oa-web demo/portal-aftersales.ts）。
 * 钉住申请守卫序（门户准入→订单存在→归属→已发货/已收货→无未完结单→类型→原因→数量/金额）、
 * 金额折算（退货/换货按订单单价，索赔取申报金额）、撤销（仅待处理）、
 * 平台处理（仅待处理/已受理、结果合法、回复必填）、乐观锁冲突与列表身份裁剪。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPortalAfterSalesServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    private final FakeAfterSalesRepository caseRepo = new FakeAfterSalesRepository();
    private final FakeOrderRepository orderRepo = new FakeOrderRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerPortalAfterSalesServiceImpl service =
            new FePartnerPortalAfterSalesServiceImpl(caseRepo, orderRepo, partnerRepo);

    // ==================== ① 申请 ====================

    @Test
    void 申请_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("售后信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(cmd(null, 1L, "return", 1, null, "原因"))).getMessage());

            Long frozen = partnerRepo.seed(ME, MY_DEPT, "frozen");
            assertEquals(PORTAL_GATE_MSG,
                    assertThrows(ServiceException.class, () -> service.create(cmd(frozen, 1L, "return", 1, null, "原因"))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified");
            assertEquals("请选择可申请售后的订单",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, 999999L, "return", 1, null, "原因"))).getMessage());

            Long other = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long otherOrder = orderRepo.seed(other, "shipped", 5, new BigDecimal("100"));
            assertEquals("不能对其他伙伴的订单申请售后",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, otherOrder, "return", 1, null, "原因"))).getMessage());

            Long draft = orderRepo.seed(partnerId, "draft", 5, new BigDecimal("100"));
            assertEquals("只有已发货或已收货的订单可以申请售后",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, draft, "return", 1, null, "原因"))).getMessage());

            Long orderId = orderRepo.seed(partnerId, "shipped", 5, new BigDecimal("100"));
            assertEquals("请选择售后类型",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, orderId, "repair", 1, null, "原因"))).getMessage());
            assertEquals("请填写售后原因",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, orderId, "return", 1, null, "  "))).getMessage());
            assertEquals("数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, orderId, "return", 0, null, "原因"))).getMessage());
            assertEquals("数量不能超过订单数量 5",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, orderId, "exchange", 6, null, "原因"))).getMessage());
            assertEquals("索赔金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, orderId, "claim", null, BigDecimal.ZERO, "原因"))).getMessage());

            Long id = service.create(cmd(partnerId, orderId, "return", 2, null, "  外壳磕碰  "));
            assertEquals("该订单已有未完结的售后单，请等处理结果",
                    assertThrows(ServiceException.class, () -> service.create(cmd(partnerId, orderId, "return", 1, null, "原因"))).getMessage());
            FePartnerPortalAfterSales c = caseRepo.selectById(id);
            assertEquals("submitted", c.getStatus());
            assertEquals("外壳磕碰", c.getReason());
        }
    }

    @Test
    void 申请_退货换货按订单单价折算金额() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long orderId = orderRepo.seed(partnerId, "received", 5, new BigDecimal("2550"));
            Long id = service.create(cmd(partnerId, orderId, "exchange", 2, null, "换新"));
            FePartnerPortalAfterSales c = caseRepo.selectById(id);
            assertEquals(new BigDecimal("5100.00"), c.getAmount(), "2 件 × 2550 元/件");
            assertEquals(Integer.valueOf(2), c.getQty());
            assertEquals("exchange", c.getType());
            assertEquals("AS-" + LocalDate.now().getYear() + "-", c.getAsNo().substring(0, 8));
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), c.getCreatedAt());
            assertNull(c.getHandledAt());
            assertNull(c.getReply());
            assertEquals(1, c.getVersion());
        }
    }

    @Test
    void 申请_索赔取申报金额且数量固定为订单数量() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long orderId = orderRepo.seed(partnerId, "shipped", 300, new BigDecimal("20"));
            Long id = service.create(cmd(partnerId, orderId, "claim", null, new BigDecimal("6500"), "游隙超差"));
            FePartnerPortalAfterSales c = caseRepo.selectById(id);
            assertEquals(new BigDecimal("6500.00"), c.getAmount());
            assertEquals(Integer.valueOf(300), c.getQty(), "索赔数量固定取订单数量");
            assertEquals("claim", c.getType());
        }
    }

    // ==================== ② 撤销 ====================

    @Test
    void 撤销_守卫序与成功() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("售后单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.cancel(null)).getMessage());
            assertEquals("售后单不存在",
                    assertThrows(ServiceException.class, () -> service.cancel(999999L)).getMessage());

            Long approved = seedCase(1L, 1L, "approved");
            assertEquals("只有待处理的售后单可以撤销",
                    assertThrows(ServiceException.class, () -> service.cancel(approved)).getMessage());

            Long id = seedCase(1L, 1L, "submitted");
            String asNo = caseRepo.selectById(id).getAsNo();
            assertEquals("售后单 " + asNo + " 已撤销", service.cancel(id));
            FePartnerPortalAfterSales c = caseRepo.selectById(id);
            assertEquals("cancelled", c.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), c.getHandledAt());
        }
    }

    // ==================== ③ 平台处理 ====================

    @Test
    void 处理_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("售后单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.handle(null, handleCmd("approved", "回复"))).getMessage());
            assertEquals("售后单不存在",
                    assertThrows(ServiceException.class, () -> service.handle(999999L, handleCmd("approved", "回复"))).getMessage());

            Long id = seedCase(1L, 1L, "submitted");
            assertEquals("请选择处理结果",
                    assertThrows(ServiceException.class, () -> service.handle(id, handleCmd("cancelled", "回复"))).getMessage());
            assertEquals("请填写处理回复",
                    assertThrows(ServiceException.class, () -> service.handle(id, handleCmd("approved", "  "))).getMessage());

            Long done = seedCase(1L, 1L, "done");
            assertEquals("只有待处理或已受理的售后单可以处理",
                    assertThrows(ServiceException.class, () -> service.handle(done, handleCmd("approved", "回复"))).getMessage());
        }
    }

    @Test
    void 处理_成功落结果与回复() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedCase(1L, 1L, "submitted");
            String asNo = caseRepo.selectById(id).getAsNo();
            assertEquals("售后单 " + asNo + " 已受理", service.handle(id, handleCmd("approved", "  已受理，寄回检测  ")));
            FePartnerPortalAfterSales c = caseRepo.selectById(id);
            assertEquals("approved", c.getStatus());
            assertEquals("已受理，寄回检测", c.getReply());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), c.getHandledAt());

            assertEquals("售后单 " + asNo + " 已完结", service.handle(id, handleCmd("done", "已补发新品")));
            assertEquals("done", caseRepo.selectById(id).getStatus());
        }
    }

    @Test
    void 处理_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedCase(1L, 1L, "submitted");
            caseRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.handle(id, handleCmd("rejected", "不符"))).getMessage());
        }
    }

    // ==================== ④ 列表身份裁剪与分页 ====================

    @Test
    void 列表_身份裁剪与分页归一() {
        seedCase(1L, 1L, "submitted");
        seedCase(1L, 2L, "done");
        seedCase(2L, 3L, "submitted");

        PageResult<FePartnerPortalAfterSales> mine = service.page(1, 10, 1L);
        assertEquals(2L, mine.getTotal(), "只看到自己伙伴的售后单");
        assertTrue(mine.getRows().stream().allMatch(c -> Long.valueOf(1L).equals(c.getPartnerId())));

        service.page(0, 0, null);
        assertEquals(1, caseRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, caseRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999, null);
        assertEquals(500, caseRepo.lastPageSize, "pageSize 上限 500");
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

    private static PartnerPortalAfterSalesCmd cmd(Long partnerId, Long orderId, String type,
                                                 Integer qty, BigDecimal claimAmount, String reason) {
        PartnerPortalAfterSalesCmd cmd = new PartnerPortalAfterSalesCmd();
        cmd.setPartnerId(partnerId);
        cmd.setOrderId(orderId);
        cmd.setType(type);
        cmd.setQty(qty);
        cmd.setClaimAmount(claimAmount);
        cmd.setReason(reason);
        return cmd;
    }

    private static PartnerPortalAfterSalesHandleCmd handleCmd(String status, String reply) {
        PartnerPortalAfterSalesHandleCmd cmd = new PartnerPortalAfterSalesHandleCmd();
        cmd.setStatus(status);
        cmd.setReply(reply);
        return cmd;
    }

    private Long seedCase(Long partnerId, Long orderId, String status) {
        FePartnerPortalAfterSales c = new FePartnerPortalAfterSales();
        c.setAsNo("AS-TEST-" + System.nanoTime());
        c.setPartnerId(partnerId);
        c.setOrderId(orderId);
        c.setOrderNo("PO-TEST");
        c.setSku("SKU-1");
        c.setProduct("电气件");
        c.setType("return");
        c.setQty(1);
        c.setAmount(new BigDecimal("100.00"));
        c.setReason("原因");
        c.setStatus(status);
        c.setCreatedAt(PortalTradeCalc.formatDate(LocalDate.now()));
        c.setVersion(1);
        c.setDelFlag("0");
        return caseRepo.insert(c);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeAfterSalesRepository implements FePartnerPortalAfterSalesRepository {
        private final Map<Long, FePartnerPortalAfterSales> rows = new LinkedHashMap<>();
        private long idSeq = 8200L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerPortalAfterSales> alive() {
            return rows.values().stream().filter(c -> !"1".equals(c.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalAfterSales> selectPage(int pageNum, int pageSize, Long partnerId) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerPortalAfterSales> list = alive().stream()
                    .filter(c -> partnerId == null || partnerId.equals(c.getPartnerId()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerPortalAfterSales selectById(Long id) {
            FePartnerPortalAfterSales stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public boolean existsOpenByOrderId(Long orderId) {
            return alive().stream().anyMatch(c -> c.getOrderId().equals(orderId)
                    && ("submitted".equals(c.getStatus()) || "approved".equals(c.getStatus())));
        }

        @Override
        public Long insert(FePartnerPortalAfterSales entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalAfterSales entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPortalAfterSales stored = rows.get(entity.getId());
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
                FePartnerPortalAfterSales c = rows.get(id);
                if (c != null && !"1".equals(c.getDelFlag())) {
                    c.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerPortalAfterSales copy(FePartnerPortalAfterSales s) {
            FePartnerPortalAfterSales d = new FePartnerPortalAfterSales();
            d.setId(s.getId());
            d.setAsNo(s.getAsNo());
            d.setPartnerId(s.getPartnerId());
            d.setOrderId(s.getOrderId());
            d.setOrderNo(s.getOrderNo());
            d.setSku(s.getSku());
            d.setProduct(s.getProduct());
            d.setType(s.getType());
            d.setQty(s.getQty());
            d.setAmount(s.getAmount());
            d.setReason(s.getReason());
            d.setStatus(s.getStatus());
            d.setCreatedAt(s.getCreatedAt());
            d.setHandledAt(s.getHandledAt());
            d.setReply(s.getReply());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeOrderRepository implements FePartnerPortalOrderRepository {
        private final Map<Long, FePartnerPortalOrder> rows = new LinkedHashMap<>();
        private long idSeq = 7100L;

        Long seed(Long partnerId, String status, int qty, BigDecimal price) {
            Long id = ++idSeq;
            FePartnerPortalOrder o = new FePartnerPortalOrder();
            o.setId(id);
            o.setOrderNo("PO-TEST-" + id);
            o.setPartnerId(partnerId);
            o.setSku("SKU-1");
            o.setProduct("电气件");
            o.setQty(qty);
            o.setPrice(price);
            o.setStatus(status);
            o.setCreatedAt(PortalTradeCalc.formatDate(LocalDate.now()));
            o.setVersion(1);
            o.setDelFlag("0");
            rows.put(id, o);
            return id;
        }

        @Override
        public PageResult<FePartnerPortalOrder> selectPage(int pageNum, int pageSize, Long partnerId) {
            throw new UnsupportedOperationException("售后测试不使用订单分页");
        }

        @Override
        public FePartnerPortalOrder selectById(Long id) {
            FePartnerPortalOrder stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : stored;
        }

        @Override
        public Long insert(FePartnerPortalOrder entity) {
            throw new UnsupportedOperationException("售后测试用 seed 播种订单");
        }

        @Override
        public int update(FePartnerPortalOrder entity) {
            throw new UnsupportedOperationException("售后测试不改订单");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("售后测试不删订单");
        }
    }

    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5100L;

        Long seed(Long ownerId, Long deptId, String status) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus(status);
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("售后测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("售后测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("售后测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("售后测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("售后测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("售后测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("售后测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("售后测试不按归属查伙伴");
        }
    }
}
