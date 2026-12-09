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
import org.flowengine.partner.application.cmd.PartnerPortalOrderCmd;
import org.flowengine.partner.application.service.impl.FePartnerPortalOrderServiceImpl;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 伙伴订单应用服务契约口径测试（契约 05 卷 §5.6 / 附录 A.100.14，真源 demo/portal.ts）。
 * 钉住创建守卫序（门户准入→目录生效→数量&gt;0）与缺省草稿/提货价、
 * 提交守卫序（仅草稿、数量单价&gt;0）、取消守卫序（已收货/已取消→已发货→原因必填）、
 * 确认收货（仅已发货）、乐观锁冲突、列表身份裁剪与分页归一。
 *
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPortalOrderServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    private final FakeOrderRepository orderRepo = new FakeOrderRepository();
    private final FakePriceItemRepository priceRepo = new FakePriceItemRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerPortalOrderServiceImpl service =
            new FePartnerPortalOrderServiceImpl(orderRepo, priceRepo, partnerRepo);

    // ==================== ① 创建 ====================

    @Test
    void 创建_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("订单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(null, "SKU-1", 5))).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(999999L, "SKU-1", 5))).getMessage());

            Long frozen = partnerRepo.seed(ME, MY_DEPT, "frozen", "channel");
            assertEquals(PORTAL_GATE_MSG,
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(frozen, "SKU-1", 5))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            assertEquals("请选择目录内生效中的产品",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(partnerId, "NO-SKU", 5))).getMessage());
            priceRepo.seed("SKU-DRAFT", "草稿产品", new BigDecimal("100"), null, null, null, "draft");
            assertEquals("请选择目录内生效中的产品",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(partnerId, "SKU-DRAFT", 5))).getMessage());

            priceRepo.seed("SKU-1", "电气件", new BigDecimal("100"), null, null, null, "active");
            assertEquals("下单数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(partnerId, "SKU-1", 0))).getMessage());
            assertEquals("下单数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(partnerId, "SKU-1", null))).getMessage());

            Long id = service.create(orderCmd(partnerId, "SKU-1", 5));
            FePartnerPortalOrder o = orderRepo.selectById(id);
            assertEquals("draft", o.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getCreatedAt());
            assertEquals(partnerId, o.getPartnerId());
            assertEquals("SKU-1", o.getSku());
            assertEquals("电气件", o.getProduct());
            assertEquals(Integer.valueOf(5), o.getQty());
            assertEquals(new BigDecimal("100"), o.getPrice(), "无促销取渠道价");
            assertTrue(o.getOrderNo().startsWith("PO-" + LocalDate.now().getYear() + "-"), "订单号前缀+年份+雪花");
            assertNull(o.getSubmittedAt());
            assertNull(o.getInquiryId());
            assertEquals(1, o.getVersion());
        }
    }

    @Test
    void 创建_促销期内取促销价() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            priceRepo.seed("SKU-P", "促销品", new BigDecimal("100"), new BigDecimal("80"),
                    daysAgo(5), daysAhead(5), "active");
            Long id = service.create(orderCmd(partnerId, "SKU-P", 2));
            assertEquals(new BigDecimal("80"), orderRepo.selectById(id).getPrice());
        }
    }

    @Test
    void 创建_备注trim空串落null() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            priceRepo.seed("SKU-1", "电气件", new BigDecimal("100"), null, null, null, "active");
            PartnerPortalOrderCmd cmd = orderCmd(partnerId, "SKU-1", 1);
            cmd.setNote("  备货  ");
            Long id = service.create(cmd);
            assertEquals("备货", orderRepo.selectById(id).getNote());
            PartnerPortalOrderCmd blank = orderCmd(partnerId, "SKU-1", 1);
            blank.setNote("   ");
            assertNull(orderRepo.selectById(service.create(blank)).getNote());
        }
    }

    // ==================== ② 提交 ====================

    @Test
    void 提交_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.submit(null)).getMessage());
            assertEquals("订单不存在",
                    assertThrows(ServiceException.class, () -> service.submit(999999L)).getMessage());
            Long submitted = seedOrder(1L, "submitted", 5, new BigDecimal("100"));
            assertEquals("只有草稿订单可以提交",
                    assertThrows(ServiceException.class, () -> service.submit(submitted)).getMessage());
            Long zeroQty = seedOrder(1L, "draft", 0, new BigDecimal("100"));
            assertEquals("订单数量与单价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.submit(zeroQty)).getMessage());
            Long zeroPrice = seedOrder(1L, "draft", 5, BigDecimal.ZERO);
            assertEquals("订单数量与单价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.submit(zeroPrice)).getMessage());
        }
    }

    @Test
    void 提交_成功落submitted与文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedOrder(1L, "draft", 5, new BigDecimal("100"));
            String orderNo = orderRepo.selectById(id).getOrderNo();
            assertEquals("订单 " + orderNo + " 已提交，等待平台确认", service.submit(id));
            FePartnerPortalOrder o = orderRepo.selectById(id);
            assertEquals("submitted", o.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getSubmittedAt());
        }
    }

    @Test
    void 提交_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedOrder(1L, "draft", 5, new BigDecimal("100"));
            orderRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.submit(id)).getMessage());
        }
    }

    // ==================== ③ 取消 ====================

    @Test
    void 取消_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.cancel(null, "原因")).getMessage());
            assertEquals("订单不存在",
                    assertThrows(ServiceException.class, () -> service.cancel(999999L, "原因")).getMessage());
            Long received = seedOrder(1L, "received", 5, new BigDecimal("100"));
            assertEquals("已收货或已取消的订单不能取消",
                    assertThrows(ServiceException.class, () -> service.cancel(received, "原因")).getMessage());
            Long cancelled = seedOrder(1L, "cancelled", 5, new BigDecimal("100"));
            assertEquals("已收货或已取消的订单不能取消",
                    assertThrows(ServiceException.class, () -> service.cancel(cancelled, "原因")).getMessage());
            Long shipped = seedOrder(1L, "shipped", 5, new BigDecimal("100"));
            assertEquals("已发货订单请走退货流程，不能直接取消",
                    assertThrows(ServiceException.class, () -> service.cancel(shipped, "原因")).getMessage());
            Long draft = seedOrder(1L, "draft", 5, new BigDecimal("100"));
            assertEquals("请填写取消原因，撤单要可追溯",
                    assertThrows(ServiceException.class, () -> service.cancel(draft, "  ")).getMessage());
            assertEquals("请填写取消原因，撤单要可追溯",
                    assertThrows(ServiceException.class, () -> service.cancel(draft, null)).getMessage());
        }
    }

    @Test
    void 取消_成功落cancelled与原因trim() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedOrder(1L, "submitted", 5, new BigDecimal("100"));
            String orderNo = orderRepo.selectById(id).getOrderNo();
            assertEquals("订单 " + orderNo + " 已取消", service.cancel(id, "  客户撤单  "));
            FePartnerPortalOrder o = orderRepo.selectById(id);
            assertEquals("cancelled", o.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getCancelledAt());
            assertEquals("客户撤单", o.getCancelReason());
        }
    }

    // ==================== ④ 确认收货 ====================

    @Test
    void 确认收货_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.confirmReceive(null)).getMessage());
            assertEquals("订单不存在",
                    assertThrows(ServiceException.class, () -> service.confirmReceive(999999L)).getMessage());
            Long draft = seedOrder(1L, "draft", 5, new BigDecimal("100"));
            assertEquals("只有已发货的订单可以确认收货",
                    assertThrows(ServiceException.class, () -> service.confirmReceive(draft)).getMessage());
        }
    }

    @Test
    void 确认收货_成功落received() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedOrder(1L, "shipped", 5, new BigDecimal("100"));
            String orderNo = orderRepo.selectById(id).getOrderNo();
            assertEquals("订单 " + orderNo + " 已确认收货", service.confirmReceive(id));
            FePartnerPortalOrder o = orderRepo.selectById(id);
            assertEquals("received", o.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getReceivedAt());
        }
    }

    // ==================== ⑤ 列表身份裁剪与分页 ====================

    @Test
    void 列表_身份裁剪与分页归一() {
        seedOrder(1L, "draft", 1, new BigDecimal("10"));
        seedOrder(1L, "submitted", 2, new BigDecimal("20"));
        seedOrder(2L, "draft", 3, new BigDecimal("30"));

        PageResult<FePartnerPortalOrder> mine = service.page(1, 10, 1L);
        assertEquals(2L, mine.getTotal(), "只看到自己伙伴的订单");
        assertTrue(mine.getRows().stream().allMatch(o -> Long.valueOf(1L).equals(o.getPartnerId())));

        service.page(0, 0, null);
        assertEquals(1, orderRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, orderRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999, null);
        assertEquals(2, orderRepo.lastPageNum);
        assertEquals(500, orderRepo.lastPageSize, "pageSize 上限 500");
        assertEquals(3L, service.page(1, 10, null).getTotal(), "partnerId 空不裁剪");
    }

    // ==================== ⑥ 平台侧确认与发货 ====================

    @Test
    void 平台确认_守卫序与成功() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.confirm(null)).getMessage());
            assertEquals("订单不存在",
                    assertThrows(ServiceException.class, () -> service.confirm(999999L)).getMessage());
            Long draft = seedOrder(1L, "draft", 5, new BigDecimal("100"));
            assertEquals("只有待确认的订单可以确认",
                    assertThrows(ServiceException.class, () -> service.confirm(draft)).getMessage());

            Long id = seedOrder(1L, "submitted", 5, new BigDecimal("100"));
            String orderNo = orderRepo.selectById(id).getOrderNo();
            assertEquals("订单 " + orderNo + " 已确认，等待发货", service.confirm(id));
            FePartnerPortalOrder o = orderRepo.selectById(id);
            assertEquals("confirmed", o.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getConfirmedAt());
        }
    }

    @Test
    void 平台发货_守卫序与成功() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.ship(null, "SF-1")).getMessage());
            assertEquals("订单不存在",
                    assertThrows(ServiceException.class, () -> service.ship(999999L, "SF-1")).getMessage());
            Long submitted = seedOrder(1L, "submitted", 5, new BigDecimal("100"));
            assertEquals("只有已确认的订单可以发货",
                    assertThrows(ServiceException.class, () -> service.ship(submitted, "SF-1")).getMessage());

            Long id = seedOrder(1L, "confirmed", 5, new BigDecimal("100"));
            assertEquals("请填写物流单号",
                    assertThrows(ServiceException.class, () -> service.ship(id, "  ")).getMessage());
            String orderNo = orderRepo.selectById(id).getOrderNo();
            assertEquals("订单 " + orderNo + " 已发货", service.ship(id, "  SF-123  "));
            FePartnerPortalOrder o = orderRepo.selectById(id);
            assertEquals("shipped", o.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getShippedAt());
            assertEquals("SF-123", o.getTrackingNo());
        }
    }

    @Test
    void 平台发货_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedOrder(1L, "confirmed", 5, new BigDecimal("100"));
            orderRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.ship(id, "SF-1")).getMessage());
        }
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

    private static PartnerPortalOrderCmd orderCmd(Long partnerId, String sku, Integer qty) {
        PartnerPortalOrderCmd cmd = new PartnerPortalOrderCmd();
        cmd.setPartnerId(partnerId);
        cmd.setSku(sku);
        cmd.setQty(qty);
        return cmd;
    }

    private static String daysAgo(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().minusDays(days));
    }

    private static String daysAhead(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().plusDays(days));
    }

    private Long seedOrder(Long partnerId, String status, int qty, BigDecimal price) {
        FePartnerPortalOrder o = new FePartnerPortalOrder();
        o.setOrderNo("PO-TEST-" + System.nanoTime());
        o.setPartnerId(partnerId);
        o.setSku("SKU-1");
        o.setProduct("电气件");
        o.setQty(qty);
        o.setPrice(price);
        o.setStatus(status);
        o.setCreatedAt(PortalTradeCalc.formatDate(LocalDate.now()));
        o.setVersion(1);
        o.setDelFlag("0");
        return orderRepo.insert(o);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeOrderRepository implements FePartnerPortalOrderRepository {
        private final Map<Long, FePartnerPortalOrder> rows = new LinkedHashMap<>();
        private long idSeq = 7100L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerPortalOrder> alive() {
            return rows.values().stream().filter(o -> !"1".equals(o.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalOrder> selectPage(int pageNum, int pageSize, Long partnerId) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerPortalOrder> list = alive().stream()
                    .filter(o -> partnerId == null || partnerId.equals(o.getPartnerId()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerPortalOrder selectById(Long id) {
            FePartnerPortalOrder stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public Long insert(FePartnerPortalOrder entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalOrder entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPortalOrder stored = rows.get(entity.getId());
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
                FePartnerPortalOrder o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerPortalOrder copy(FePartnerPortalOrder s) {
            FePartnerPortalOrder d = new FePartnerPortalOrder();
            d.setId(s.getId());
            d.setOrderNo(s.getOrderNo());
            d.setPartnerId(s.getPartnerId());
            d.setSku(s.getSku());
            d.setProduct(s.getProduct());
            d.setQty(s.getQty());
            d.setPrice(s.getPrice());
            d.setStatus(s.getStatus());
            d.setCreatedAt(s.getCreatedAt());
            d.setSubmittedAt(s.getSubmittedAt());
            d.setConfirmedAt(s.getConfirmedAt());
            d.setShippedAt(s.getShippedAt());
            d.setReceivedAt(s.getReceivedAt());
            d.setCancelledAt(s.getCancelledAt());
            d.setCancelReason(s.getCancelReason());
            d.setTrackingNo(s.getTrackingNo());
            d.setInquiryId(s.getInquiryId());
            d.setNote(s.getNote());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakePriceItemRepository implements FePartnerPriceItemRepository {
        private final Map<String, FePartnerPriceItem> rows = new LinkedHashMap<>();

        void seed(String sku, String product, BigDecimal channelPrice, BigDecimal promoPrice,
                  String promoStart, String promoEnd, String status) {
            FePartnerPriceItem item = new FePartnerPriceItem();
            item.setSku(sku).setProduct(product).setChannelPrice(channelPrice).setPromoPrice(promoPrice)
                    .setPromoStart(promoStart).setPromoEnd(promoEnd).setStatus(status).setVersion(1).setDelFlag("0");
            rows.put(sku, item);
        }

        @Override
        public FePartnerPriceItem selectBySku(String sku) {
            FePartnerPriceItem item = rows.get(sku);
            return item == null || "1".equals(item.getDelFlag()) ? null : item;
        }

        @Override
        public FePartnerPriceItem selectById(Long id) {
            throw new UnsupportedOperationException("订单测试按 SKU 查价盘");
        }

        @Override
        public PageResult<FePartnerPriceItem> selectPage(int pageNum, int pageSize, FePartnerPriceItemQuery query) {
            throw new UnsupportedOperationException("订单测试不使用价盘分页");
        }

        @Override
        public long countBySku(String sku) {
            throw new UnsupportedOperationException("订单测试不查 SKU 计数");
        }

        @Override
        public List<FePartnerPriceItem> selectAll() {
            throw new UnsupportedOperationException("订单测试不查全量价盘");
        }

        @Override
        public Long insert(FePartnerPriceItem entity) {
            throw new UnsupportedOperationException("订单测试用 seed 播种价盘");
        }

        @Override
        public int update(FePartnerPriceItem entity) {
            throw new UnsupportedOperationException("订单测试不改价盘");
        }
    }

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
            throw new UnsupportedOperationException("订单测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("订单测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("订单测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("订单测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("订单测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("订单测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("订单测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("订单测试不按归属查伙伴");
        }
    }
}