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
import org.flowengine.partner.application.cmd.PartnerPortalInquiryCmd;
import org.flowengine.partner.application.service.impl.FePartnerPortalInquiryServiceImpl;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalInquiry;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerPortalInquiryRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 门户询价应用服务契约口径测试（契约 05 卷 §5.6 / 附录 A.100.14，真源 demo/portal.ts）。
 * 20261116-chenweihua：钉住创建守卫序（门户准入→校验外壳「询价被拦截：」分号拼接）、缺省 submitted、
 * 接受报价守卫序（仅已报价→报价过期）、跨资源生成待确认订单（price=quotedPrice??0、inquiryId 回填）并闭环 closed、
 * 乐观锁冲突不产生孤儿订单、列表身份裁剪与分页归一。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPortalInquiryServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    private final FakeInquiryRepository inquiryRepo = new FakeInquiryRepository();
    private final FakePriceItemRepository priceRepo = new FakePriceItemRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FakeOrderRepository orderRepo = new FakeOrderRepository();
    private final FePartnerPortalInquiryServiceImpl service =
            new FePartnerPortalInquiryServiceImpl(inquiryRepo, priceRepo, partnerRepo, orderRepo);

    // ==================== ① 创建 ====================

    @Test
    void 创建_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("询价信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(null, "SKU-1", 5, new BigDecimal("90")))).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(999999L, "SKU-1", 5, new BigDecimal("90")))).getMessage());

            Long frozen = partnerRepo.seed(ME, MY_DEPT, "frozen", "channel");
            assertEquals(PORTAL_GATE_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(frozen, "SKU-1", 5, new BigDecimal("90")))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            assertEquals("询价被拦截：请选择目录内生效中的产品；询价数量必须大于 0；目标价必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(partnerId, "NO-SKU", 0, BigDecimal.ZERO))).getMessage());

            priceRepo.seed("SKU-1", "电气件", new BigDecimal("100"), "active");
            assertEquals("询价被拦截：询价数量必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(partnerId, "SKU-1", 0, new BigDecimal("90")))).getMessage());
            assertEquals("询价被拦截：目标价必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(partnerId, "SKU-1", 5, BigDecimal.ZERO))).getMessage());

            Long id = service.create(inqCmd(partnerId, "SKU-1", 5, new BigDecimal("90")));
            FePartnerPortalInquiry x = inquiryRepo.selectById(id);
            assertEquals("submitted", x.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), x.getCreatedAt());
            assertEquals(partnerId, x.getPartnerId());
            assertEquals("SKU-1", x.getSku());
            assertEquals("电气件", x.getProduct());
            assertEquals(Integer.valueOf(5), x.getQty());
            assertEquals(new BigDecimal("90"), x.getTargetPrice());
            assertTrue(x.getInqNo().startsWith("INQ-" + LocalDate.now().getYear() + "-"), "询价单号前缀+年份+雪花");
            assertNull(x.getQuotedPrice());
            assertNull(x.getQuoteValidTo());
            assertEquals(1, x.getVersion());
        }
    }

    @Test
    void 创建_目录失效与多条原因分号拼接() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            priceRepo.seed("SKU-DRAFT", "草稿产品", new BigDecimal("100"), "draft");
            assertEquals("询价被拦截：请选择目录内生效中的产品；询价数量必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.create(inqCmd(partnerId, "SKU-DRAFT", 0, new BigDecimal("90")))).getMessage());
        }
    }

    // ==================== ② 接受报价 ====================

    @Test
    void 接受_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("询价 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.accept(null)).getMessage());
            assertEquals("询价不存在",
                    assertThrows(ServiceException.class, () -> service.accept(999999L)).getMessage());
            Long submitted = seedInquiry(1L, "submitted", null, null);
            assertEquals("只有已报价的询价可以接受",
                    assertThrows(ServiceException.class, () -> service.accept(submitted)).getMessage());
            Long expired = seedInquiry(1L, "quoted", new BigDecimal("88"), daysAgo(1));
            assertEquals("报价已过有效期，请重新询价",
                    assertThrows(ServiceException.class, () -> service.accept(expired)).getMessage());
        }
    }

    @Test
    void 接受_生成待确认订单并闭环询价() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedInquiry(1L, "quoted", new BigDecimal("88"), daysAhead(5));
            String msg = service.accept(id);
            assertEquals("closed", inquiryRepo.selectById(id).getStatus(), "询价闭环");

            List<FePartnerPortalOrder> orders = orderRepo.selectPage(1, 10, null).getRows();
            assertEquals(1, orders.size(), "跨资源生成一笔订单");
            FePartnerPortalOrder o = orders.get(0);
            assertEquals("submitted", o.getStatus());
            assertEquals(new BigDecimal("88"), o.getPrice(), "订单价取报价");
            assertEquals(id, o.getInquiryId(), "回填来源询价 id");
            assertEquals(Long.valueOf(1L), o.getPartnerId());
            assertEquals("SKU-1", o.getSku());
            assertEquals("电气件", o.getProduct());
            assertEquals(Integer.valueOf(5), o.getQty());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getCreatedAt());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), o.getSubmittedAt());
            assertTrue(o.getOrderNo().startsWith("PO-" + LocalDate.now().getYear() + "-"));
            assertEquals("已接受报价并生成订单 " + o.getOrderNo() + "（待确认）", msg);
        }
    }

    @Test
    void 接受_报价空兜底零价() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedInquiry(1L, "quoted", null, daysAhead(5));
            service.accept(id);
            FePartnerPortalOrder o = orderRepo.selectPage(1, 10, null).getRows().get(0);
            assertEquals(BigDecimal.ZERO, o.getPrice(), "quotedPrice 空兜底 0");
        }
    }

    @Test
    void 接受_报价有效期今日当天可接受() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedInquiry(1L, "quoted", new BigDecimal("88"), PortalTradeCalc.formatDate(LocalDate.now()));
            service.accept(id);
            assertEquals("closed", inquiryRepo.selectById(id).getStatus());
            assertEquals(1, orderRepo.selectPage(1, 10, null).getRows().size());
        }
    }

    @Test
    void 接受_乐观锁冲突不产生孤儿订单() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = seedInquiry(1L, "quoted", new BigDecimal("88"), daysAhead(5));
            inquiryRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.accept(id)).getMessage());
            assertEquals(0L, orderRepo.selectPage(1, 10, null).getTotal(), "先闭环询价冲突即拦截，未 insert 订单");
            assertEquals("quoted", inquiryRepo.selectById(id).getStatus(), "冲突未改状态");
        }
    }

    // ==================== ③ 列表身份裁剪与分页 ====================

    @Test
    void 列表_身份裁剪与分页归一() {
        seedInquiry(1L, "submitted", null, null);
        seedInquiry(1L, "quoted", new BigDecimal("88"), daysAhead(5));
        seedInquiry(2L, "submitted", null, null);

        PageResult<FePartnerPortalInquiry> mine = service.page(1, 10, 1L);
        assertEquals(2L, mine.getTotal(), "只看到自己伙伴的询价");
        assertTrue(mine.getRows().stream().allMatch(x -> Long.valueOf(1L).equals(x.getPartnerId())));

        service.page(0, 0, null);
        assertEquals(1, inquiryRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, inquiryRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999, null);
        assertEquals(2, inquiryRepo.lastPageNum);
        assertEquals(500, inquiryRepo.lastPageSize, "pageSize 上限 500");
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

    private static PartnerPortalInquiryCmd inqCmd(Long partnerId, String sku, Integer qty, BigDecimal targetPrice) {
        PartnerPortalInquiryCmd cmd = new PartnerPortalInquiryCmd();
        cmd.setPartnerId(partnerId);
        cmd.setSku(sku);
        cmd.setQty(qty);
        cmd.setTargetPrice(targetPrice);
        return cmd;
    }

    private static String daysAgo(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().minusDays(days));
    }

    private static String daysAhead(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().plusDays(days));
    }

    private Long seedInquiry(Long partnerId, String status, BigDecimal quotedPrice, String quoteValidTo) {
        FePartnerPortalInquiry x = new FePartnerPortalInquiry();
        x.setInqNo("INQ-TEST-" + System.nanoTime());
        x.setPartnerId(partnerId);
        x.setSku("SKU-1");
        x.setProduct("电气件");
        x.setQty(5);
        x.setTargetPrice(new BigDecimal("90"));
        x.setStatus(status);
        x.setCreatedAt(PortalTradeCalc.formatDate(LocalDate.now()));
        x.setQuotedPrice(quotedPrice);
        x.setQuoteValidTo(quoteValidTo);
        x.setVersion(1);
        x.setDelFlag("0");
        return inquiryRepo.insert(x);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeInquiryRepository implements FePartnerPortalInquiryRepository {
        private final Map<Long, FePartnerPortalInquiry> rows = new LinkedHashMap<>();
        private long idSeq = 8100L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerPortalInquiry> alive() {
            return rows.values().stream().filter(x -> !"1".equals(x.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalInquiry> selectPage(int pageNum, int pageSize, Long partnerId) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerPortalInquiry> list = alive().stream()
                    .filter(x -> partnerId == null || partnerId.equals(x.getPartnerId()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerPortalInquiry selectById(Long id) {
            FePartnerPortalInquiry stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public Long insert(FePartnerPortalInquiry entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalInquiry entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPortalInquiry stored = rows.get(entity.getId());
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
                FePartnerPortalInquiry x = rows.get(id);
                if (x != null && !"1".equals(x.getDelFlag())) {
                    x.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerPortalInquiry copy(FePartnerPortalInquiry s) {
            FePartnerPortalInquiry d = new FePartnerPortalInquiry();
            d.setId(s.getId());
            d.setInqNo(s.getInqNo());
            d.setPartnerId(s.getPartnerId());
            d.setSku(s.getSku());
            d.setProduct(s.getProduct());
            d.setQty(s.getQty());
            d.setTargetPrice(s.getTargetPrice());
            d.setNote(s.getNote());
            d.setStatus(s.getStatus());
            d.setCreatedAt(s.getCreatedAt());
            d.setQuotedPrice(s.getQuotedPrice());
            d.setQuotedAt(s.getQuotedAt());
            d.setQuoteValidTo(s.getQuoteValidTo());
            d.setQuoteNote(s.getQuoteNote());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeOrderRepository implements FePartnerPortalOrderRepository {
        private final Map<Long, FePartnerPortalOrder> rows = new LinkedHashMap<>();
        private long idSeq = 7100L;

        private List<FePartnerPortalOrder> alive() {
            return rows.values().stream().filter(o -> !"1".equals(o.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerPortalOrder> selectPage(int pageNum, int pageSize, Long partnerId) {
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
            return stored == null || "1".equals(stored.getDelFlag()) ? null : stored;
        }

        @Override
        public Long insert(FePartnerPortalOrder entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerPortalOrder entity) {
            throw new UnsupportedOperationException("询价测试只 insert 订单");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("询价测试不删订单");
        }
    }

    private static final class FakePriceItemRepository implements FePartnerPriceItemRepository {
        private final Map<String, FePartnerPriceItem> rows = new LinkedHashMap<>();

        void seed(String sku, String product, BigDecimal channelPrice, String status) {
            FePartnerPriceItem item = new FePartnerPriceItem();
            item.setSku(sku).setProduct(product).setChannelPrice(channelPrice).setStatus(status)
                    .setVersion(1).setDelFlag("0");
            rows.put(sku, item);
        }

        @Override
        public FePartnerPriceItem selectBySku(String sku) {
            FePartnerPriceItem item = rows.get(sku);
            return item == null || "1".equals(item.getDelFlag()) ? null : item;
        }

        @Override
        public FePartnerPriceItem selectById(Long id) {
            throw new UnsupportedOperationException("询价测试按 SKU 查价盘");
        }

        @Override
        public PageResult<FePartnerPriceItem> selectPage(int pageNum, int pageSize, FePartnerPriceItemQuery query) {
            throw new UnsupportedOperationException("询价测试不使用价盘分页");
        }

        @Override
        public long countBySku(String sku) {
            throw new UnsupportedOperationException("询价测试不查 SKU 计数");
        }

        @Override
        public List<FePartnerPriceItem> selectAll() {
            throw new UnsupportedOperationException("询价测试不查全量价盘");
        }

        @Override
        public Long insert(FePartnerPriceItem entity) {
            throw new UnsupportedOperationException("询价测试用 seed 播种价盘");
        }

        @Override
        public int update(FePartnerPriceItem entity) {
            throw new UnsupportedOperationException("询价测试不改价盘");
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
            throw new UnsupportedOperationException("询价测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("询价测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("询价测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("询价测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("询价测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("询价测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("询价测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("询价测试不按归属查伙伴");
        }
    }
}