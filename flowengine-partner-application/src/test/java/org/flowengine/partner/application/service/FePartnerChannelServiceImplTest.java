package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerSelloutActionCmd;
import org.flowengine.partner.application.cmd.PartnerSelloutCmd;
import org.flowengine.partner.application.cmd.PartnerStoreCloseCmd;
import org.flowengine.partner.application.cmd.PartnerStoreExpandCmd;
import org.flowengine.partner.application.service.impl.FePartnerChannelServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.domain.query.FePartnerPosMonthlyQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerSelloutOrderQuery;
import org.flowengine.partner.domain.query.FePartnerTerminalStoreQuery;
import org.flowengine.partner.domain.repository.FePartnerPosMonthlyRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSelloutOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerTerminalStoreRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 渠道门店与报单应用服务契约口径测试（契约 03 卷 §3.3 专项族 channel，真源 demo/channel.ts）。
 * 钉住报单守卫序/拦截文案累积、门店 lastOrderAt 副作用、发货/签收/退货状态机、
 * 退货回写当月 POS returns（无行建行/有行累加）、扩铺 min(target,covered+4) 与百分比文案、
 * 闭店/恢复营业分支、父伙伴 owner 档范围收敛与空集合早退。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerChannelServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long P1 = 90001L;
    private static final Long P2 = 90002L;
    private static final Long S1 = 50001L;
    private static final Long S2 = 50002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String SCOPE_DENIED = "没有权限操作该伙伴";
    private static final LocalDate TODAY = LocalDate.now();
    private static final String MONTH = TODAY.format(DateTimeFormatter.ofPattern("yyyy-MM"));
    private static final String ORDER_NO_1 = "SO" + TODAY.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "001";

    private final FakeStoreRepository storeRepo = new FakeStoreRepository();
    private final FakeSelloutOrderRepository orderRepo = new FakeSelloutOrderRepository();
    private final FakePosMonthlyRepository posRepo = new FakePosMonthlyRepository();
    private final FakePriceItemRepository priceRepo = new FakePriceItemRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerChannelServiceImpl service =
            new FePartnerChannelServiceImpl(storeRepo, orderRepo, posRepo, priceRepo, partnerRepo);

    // ==================== 终端报单 ====================

    @Test
    void 报单创建_默认值与门店lastOrderAt副作用() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        priceRepo.seedSku("SKU-1");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSelloutCmd cmd = selloutCmd(P1, S1);
            cmd.setSku(" SKU-1 ");
            assertEquals("终端订单已创建，待发货", service.createSellout(cmd));

            FePartnerSelloutOrder order = orderRepo.selectById(501L);
            assertNotNull(order);
            assertEquals(ORDER_NO_1, order.getOrderNo());
            assertEquals("pending", order.getStatus());
            assertEquals("SKU-1", order.getSku(), "sku trim");
            assertEquals("整机", order.getLine());
            assertEquals(bd("5"), order.getQty());
            assertEquals(bd("10"), order.getAmount());
            assertEquals(TODAY.toString(), order.getOrderDate());
            assertEquals(1, order.getVersion());
            assertEquals("0", order.getDelFlag());
            assertEquals("tester", order.getCreateBy());

            FePartnerTerminalStore store = storeRepo.selectById(S1);
            assertEquals(TODAY.toString(), store.getLastOrderAt(), "报单成功维护 lastOrderAt");
            assertEquals(2, store.getVersion(), "门店行版本+1");

            // 第二单编号递增
            assertEquals("终端订单已创建，待发货", service.createSellout(selloutCmd(P1, S1)));
            assertEquals(ORDER_NO_1.substring(0, ORDER_NO_1.length() - 3) + "002",
                    orderRepo.selectById(502L).getOrderNo());
        }
    }

    @Test
    void 报单创建_入参与父伙伴守卫序() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("终端报单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createSellout(null)).getMessage());
            PartnerSelloutCmd noIds = new PartnerSelloutCmd();
            assertEquals("请先选择伙伴与终端门店",
                    assertThrows(ServiceException.class, () -> service.createSellout(noIds)).getMessage());
            PartnerSelloutCmd unknownPartner = selloutCmd(999999L, S1);
            assertEquals("伙伴不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.createSellout(unknownPartner)).getMessage());
            PartnerSelloutCmd foreign = selloutCmd(P2, S1);
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.createSellout(foreign)).getMessage());
        }
    }

    @Test
    void 报单创建_拦截文案逐条与累积() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        priceRepo.seedSku("SKU-1");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            // 门店不存在（父伙伴守卫先过）
            assertEquals("下单被拦截：门店不存在",
                    assertThrows(ServiceException.class, () -> service.createSellout(selloutCmd(P1, 999999L))).getMessage());

            // 门店不属于该伙伴
            storeRepo.seed(S2, P2, "active", "[\"整机\"]", 8, 20);
            assertEquals("下单被拦截：门店「门店" + S2 + "」不属于该伙伴",
                    assertThrows(ServiceException.class, () -> service.createSellout(selloutCmd(P1, S2))).getMessage());

            // 闭店带原因
            storeRepo.seed(S1, P1, "closed", "[\"整机\"]", 8, 20);
            FePartnerTerminalStore closed = storeRepo.rows.get(S1);
            closed.setCloseReason("租约到期");
            assertEquals("下单被拦截：门店已闭店：租约到期",
                    assertThrows(ServiceException.class, () -> service.createSellout(selloutCmd(P1, S1))).getMessage());

            // 装修中
            closed.setStatus("renovating");
            assertEquals("下单被拦截：门店装修中，暂停下单",
                    assertThrows(ServiceException.class, () -> service.createSellout(selloutCmd(P1, S1))).getMessage());

            // 产品线未铺货（已铺列表展示）
            closed.setStatus("active");
            PartnerSelloutCmd otherLine = selloutCmd(P1, S1);
            otherLine.setLine("配件");
            assertEquals("下单被拦截：产品线「配件」未在该门店铺货（已铺：整机）",
                    assertThrows(ServiceException.class, () -> service.createSellout(otherLine)).getMessage());

            // SKU 不在价盘
            PartnerSelloutCmd unknownSku = selloutCmd(P1, S1);
            unknownSku.setSku("SKU-X");
            assertEquals("下单被拦截：SKU「SKU-X」不在价盘内",
                    assertThrows(ServiceException.class, () -> service.createSellout(unknownSku)).getMessage());

            // 多问题累积（demo 顺序：闭店→产品线→SKU→数量→金额），qty/amount null 归一为 0
            closed.setStatus("closed");
            closed.setCloseReason(null);
            closed.setLines("[]");
            PartnerSelloutCmd bad = new PartnerSelloutCmd();
            bad.setPartnerId(P1);
            bad.setStoreId(S1);
            assertEquals("下单被拦截：门店已闭店：原因未记录；产品线「」未在该门店铺货（已铺：无）；未选择 SKU；数量必须大于 0；金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createSellout(bad)).getMessage());
        }
    }

    @Test
    void 报单创建_门店版本冲突整体失败() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        priceRepo.seedSku("SKU-1");
        storeRepo.failNextUpdate = true;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.createSellout(selloutCmd(P1, S1))).getMessage());
        }
    }

    // ==================== 发货 / 签收 / 退货 ====================

    @Test
    void 订单动作_守卫序文案() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        Long mineOrder = seedOrder(P1, S1, "pending", "10");
        Long foreignOrder = seedOrder(P2, S2, "pending", "10");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("终端订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.ship(null)).getMessage());
            assertEquals("终端订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.ship(actionCmd(null))).getMessage());
            assertEquals("终端订单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.ship(actionCmd(999999L))).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.ship(actionCmd(foreignOrder))).getMessage());

            Long received = seedOrder(P1, S1, "received", "10");
            assertEquals("只有待发货的订单可以发货",
                    assertThrows(ServiceException.class, () -> service.ship(actionCmd(received))).getMessage());
            assertEquals("只有已发货的订单可以签收",
                    assertThrows(ServiceException.class, () -> service.receive(actionCmd(mineOrder))).getMessage());
            Long shipped = seedOrder(P1, S1, "shipped", "10");
            assertEquals("只有已签收的订单可以退货",
                    assertThrows(ServiceException.class, () -> service.returnOrder(actionCmd(shipped))).getMessage());
            PartnerSelloutActionCmd noReason = actionCmd(received);
            assertEquals("请填写退货原因，动销口径要能追溯",
                    assertThrows(ServiceException.class, () -> service.returnOrder(noReason)).getMessage());
        }
    }

    @Test
    void 发货签收_状态机与文案() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        Long orderId = seedOrder(P1, S1, "pending", "10");
        String orderNo = orderRepo.selectById(orderId).getOrderNo();
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("订单 " + orderNo + " 已发货", service.ship(actionCmd(orderId)));
            FePartnerSelloutOrder shipped = orderRepo.selectById(orderId);
            assertEquals("shipped", shipped.getStatus());
            assertEquals(2, shipped.getVersion());
            assertEquals("tester", shipped.getUpdateBy());

            assertEquals("订单 " + orderNo + " 已签收", service.receive(actionCmd(orderId)));
            assertEquals("received", orderRepo.selectById(orderId).getStatus());
        }
    }

    @Test
    void 退货_无POS行建行_returns取金额scale2() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        Long orderId = seedOrder(P1, S1, "received", "12.345");
        String orderNo = orderRepo.selectById(orderId).getOrderNo();
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSelloutActionCmd cmd = actionCmd(orderId);
            cmd.setReason(" 质量问题 ");
            assertEquals("订单 " + orderNo + " 已退货，动销与退货率将同步更新", service.returnOrder(cmd));

            FePartnerSelloutOrder order = orderRepo.selectById(orderId);
            assertEquals("returned", order.getStatus());
            assertEquals("质量问题", order.getReturnReason(), "reason trim");

            FePartnerPosMonthly pos = posRepo.selectByPartnerIdAndMonth(P1, MONTH);
            assertNotNull(pos, "无行建当月 POS");
            assertEquals(BigDecimal.ZERO, pos.getSellIn());
            assertEquals(BigDecimal.ZERO, pos.getSellOut());
            assertEquals(bd("12.35"), pos.getReturns(), "12.345 → scale2 HALF_UP");
            assertEquals(1, pos.getVersion());
            assertEquals("0", pos.getDelFlag());
        }
    }

    @Test
    void 退货_有POS行累加_冲突整体失败() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        FePartnerPosMonthly existing = new FePartnerPosMonthly();
        existing.setPartnerId(P1);
        existing.setMonth(MONTH);
        existing.setSellIn(bd("100"));
        existing.setSellOut(bd("80"));
        existing.setReturns(bd("1.00"));
        existing.setDelFlag("0");
        existing.setVersion(1);
        posRepo.insert(existing);

        Long orderId = seedOrder(P1, S1, "received", "2.5");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSelloutActionCmd cmd = actionCmd(orderId);
            cmd.setReason("滞销退回");
            service.returnOrder(cmd);
            FePartnerPosMonthly pos = posRepo.selectByPartnerIdAndMonth(P1, MONTH);
            assertEquals(bd("3.50"), pos.getReturns(), "1.00+2.5 scale2");
            assertEquals(bd("100"), pos.getSellIn(), "不动 sellIn/sellOut");
            assertEquals(2, pos.getVersion());

            Long second = seedOrder(P1, S1, "received", "1");
            PartnerSelloutActionCmd cmd2 = actionCmd(second);
            cmd2.setReason("再退");
            posRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.returnOrder(cmd2)).getMessage());
        }
    }

    // ==================== 门店动作 ====================

    @Test
    void 扩铺_成功文案与覆盖数() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerStoreExpandCmd cmd = new PartnerStoreExpandCmd();
            cmd.setLine(" 配件 ");
            assertEquals("「门店" + S1 + "」已铺货「配件」，铺货率提升至 60%", service.expand(S1, cmd));
            FePartnerTerminalStore store = storeRepo.selectById(S1);
            assertEquals("[\"整机\",\"配件\"]", store.getLines());
            assertEquals(12, store.getCoveredSkus(), "min(20, 8+4)");
            assertEquals(2, store.getVersion());
        }
    }

    @Test
    void 扩铺_守卫序文案() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        storeRepo.seed(S2, P2, "active", "[\"整机\"]", 8, 20);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("门店 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.expand(null, new PartnerStoreExpandCmd())).getMessage());
            assertEquals("门店不存在",
                    assertThrows(ServiceException.class, () -> service.expand(999999L, new PartnerStoreExpandCmd())).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.expand(S2, new PartnerStoreExpandCmd())).getMessage());

            storeRepo.rows.get(S1).setStatus("closed");
            PartnerStoreExpandCmd lineCmd = new PartnerStoreExpandCmd();
            lineCmd.setLine("配件");
            assertEquals("已闭店门店不能扩铺，请先重新开店",
                    assertThrows(ServiceException.class, () -> service.expand(S1, lineCmd)).getMessage());
            storeRepo.rows.get(S1).setStatus("active");

            assertEquals("请选择要铺货的产品线",
                    assertThrows(ServiceException.class, () -> service.expand(S1, null)).getMessage());
            assertEquals("请选择要铺货的产品线",
                    assertThrows(ServiceException.class, () -> service.expand(S1, new PartnerStoreExpandCmd())).getMessage());
            PartnerStoreExpandCmd dup = new PartnerStoreExpandCmd();
            dup.setLine("整机");
            assertEquals("产品线「整机」已铺货，无需重复扩铺",
                    assertThrows(ServiceException.class, () -> service.expand(S1, dup)).getMessage());
        }
    }

    @Test
    void 扩铺_封顶target与版本冲突() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 18, 20);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerStoreExpandCmd cmd = new PartnerStoreExpandCmd();
            cmd.setLine("配件");
            assertEquals("「门店" + S1 + "」已铺货「配件」，铺货率提升至 100%", service.expand(S1, cmd));
            assertEquals(20, storeRepo.selectById(S1).getCoveredSkus(), "min(20, 18+4)=20");

            storeRepo.failNextUpdate = true;
            PartnerStoreExpandCmd cmd2 = new PartnerStoreExpandCmd();
            cmd2.setLine("耗材");
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.expand(S1, cmd2)).getMessage());
        }
    }

    @Test
    void 闭店_守卫序与成功() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        storeRepo.seed(S2, P2, "active", "[\"整机\"]", 8, 20);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("门店 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.close(null)).getMessage());
            assertEquals("门店 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.close(new PartnerStoreCloseCmd())).getMessage());
            assertEquals("该门店已闭店或不存在",
                    assertThrows(ServiceException.class, () -> service.close(closeCmd(999999L, "原因"))).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.close(closeCmd(S2, "原因"))).getMessage());
            assertEquals("请填写闭店原因，渠道结构要能追溯",
                    assertThrows(ServiceException.class, () -> service.close(closeCmd(S1, " "))).getMessage());

            assertEquals("门店「门店" + S1 + "」已闭店，新订单将被拦截", service.close(closeCmd(S1, " 战略调整 ")));
            FePartnerTerminalStore store = storeRepo.selectById(S1);
            assertEquals("closed", store.getStatus());
            assertEquals("战略调整", store.getCloseReason());
            assertEquals("该门店已闭店或不存在",
                    assertThrows(ServiceException.class, () -> service.close(closeCmd(S1, "再闭"))).getMessage());
        }
    }

    @Test
    void 恢复营业_闭店与装修分支() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        storeRepo.seed(S1, P1, "closed", "[\"整机\"]", 8, 20);
        storeRepo.rows.get(S1).setCloseReason("租约到期");
        storeRepo.seed(S2, P1, "renovating", "[\"整机\"]", 8, 20);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("门店 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.reopen(new PartnerStoreCloseCmd())).getMessage());
            assertEquals("门店「门店" + S1 + "」已重新营业", service.reopen(closeCmd(S1, null)));
            FePartnerTerminalStore reopened = storeRepo.selectById(S1);
            assertEquals("active", reopened.getStatus());
            assertNull(reopened.getCloseReason(), "清 closeReason");
            assertEquals("只有闭店或装修中的门店可以恢复营业",
                    assertThrows(ServiceException.class, () -> service.reopen(closeCmd(S1, null))).getMessage());

            assertEquals("门店「门店" + S2 + "」装修完成，恢复营业", service.reopen(closeCmd(S2, null)));
            assertEquals("active", storeRepo.selectById(S2).getStatus());
        }
    }

    // ==================== 列表范围 ====================

    @Test
    void 三列表_父伙伴owner档收敛与空集合早退() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        storeRepo.seed(S1, P1, "active", "[\"整机\"]", 8, 20);
        storeRepo.seed(S2, P2, "active", "[\"整机\"]", 8, 20);
        seedOrder(P1, S1, "pending", "10");
        seedOrder(P2, S2, "pending", "10");
        FePartnerPosMonthly pos1 = new FePartnerPosMonthly();
        pos1.setPartnerId(P1);
        pos1.setMonth(MONTH);
        pos1.setDelFlag("0");
        pos1.setVersion(1);
        posRepo.insert(pos1);
        FePartnerPosMonthly pos2 = new FePartnerPosMonthly();
        pos2.setPartnerId(P2);
        pos2.setMonth(MONTH);
        pos2.setDelFlag("0");
        pos2.setVersion(1);
        posRepo.insert(pos2);

        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.storePage(1, 10, null).getTotal(), "默认 mine");
            assertEquals(1, service.selloutPage(1, 10, null).getTotal());
            assertEquals(1, service.posPage(1, 10, null).getTotal());

            FePartnerTerminalStoreQuery dept = new FePartnerTerminalStoreQuery();
            dept.setScope("dept");
            assertEquals(1, service.storePage(1, 10, dept).getTotal());
            FePartnerTerminalStoreQuery all = new FePartnerTerminalStoreQuery();
            all.setScope("all");
            assertEquals(1, service.storePage(1, 10, all).getTotal(), "非超管 all 降级 mine");

            PageResult<FePartnerTerminalStore> capped = service.storePage(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerTerminalStoreQuery all = new FePartnerTerminalStoreQuery();
            all.setScope("all");
            assertEquals(2, service.storePage(1, 10, all).getTotal(), "超管 all 不收敛");
            FePartnerSelloutOrderQuery allOrders = new FePartnerSelloutOrderQuery();
            allOrders.setScope("all");
            assertEquals(2, service.selloutPage(1, 10, allOrders).getTotal());
            FePartnerPosMonthlyQuery allPos = new FePartnerPosMonthlyQuery();
            allPos.setScope("all");
            assertEquals(2, service.posPage(1, 10, allPos).getTotal());
        }
        try (MockedStatic<LoginHelper> login = loginAs(9999L, 9999L)) {
            PageResult<FePartnerTerminalStore> empty = service.storePage(1, 10, null);
            assertEquals(0, empty.getTotal(), "名下无伙伴 → 空集合早退");
            assertTrue(empty.getRows().isEmpty());
            assertEquals(0, service.selloutPage(1, 10, null).getTotal());
            assertEquals(0, service.posPage(1, 10, null).getTotal());
        }
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private PartnerSelloutCmd selloutCmd(Long partnerId, Long storeId) {
        PartnerSelloutCmd cmd = new PartnerSelloutCmd();
        cmd.setPartnerId(partnerId);
        cmd.setStoreId(storeId);
        cmd.setSku("SKU-1");
        cmd.setLine("整机");
        cmd.setQty(bd("5"));
        cmd.setAmount(bd("10"));
        return cmd;
    }

    private PartnerSelloutActionCmd actionCmd(Long id) {
        PartnerSelloutActionCmd cmd = new PartnerSelloutActionCmd();
        cmd.setId(id);
        return cmd;
    }

    private PartnerStoreCloseCmd closeCmd(Long id, String reason) {
        PartnerStoreCloseCmd cmd = new PartnerStoreCloseCmd();
        cmd.setId(id);
        cmd.setReason(reason);
        return cmd;
    }

    private Long seedOrder(Long partnerId, Long storeId, String status, String amount) {
        FePartnerSelloutOrder order = new FePartnerSelloutOrder();
        order.setOrderNo("SO-TEST-" + partnerId + "-" + status + "-" + orderRepo.rows.size());
        order.setPartnerId(partnerId);
        order.setStoreId(storeId);
        order.setSku("SKU-1");
        order.setLine("整机");
        order.setQty(bd("1"));
        order.setAmount(bd(amount));
        order.setOrderDate(TODAY.toString());
        order.setStatus(status);
        order.setDelFlag("0");
        order.setVersion(1);
        return orderRepo.insert(order);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeStoreRepository implements FePartnerTerminalStoreRepository {
        private final Map<Long, FePartnerTerminalStore> rows = new LinkedHashMap<>();
        boolean failNextUpdate;

        void seed(Long id, Long partnerId, String status, String linesJson, int covered, int target) {
            FePartnerTerminalStore s = new FePartnerTerminalStore();
            s.setId(id);
            s.setStoreNo("ST-" + id);
            s.setName("门店" + id);
            s.setPartnerId(partnerId);
            s.setRegion("华东");
            s.setCity("上海");
            s.setType("旗舰店");
            s.setStatus(status);
            s.setCoveredSkus(covered);
            s.setTargetSkus(target);
            s.setLines(linesJson);
            s.setOpenedAt(TODAY.minusDays(100).toString());
            s.setDelFlag("0");
            s.setVersion(1);
            rows.put(id, s);
        }

        @Override
        public FePartnerTerminalStore selectById(Long id) {
            FePartnerTerminalStore o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public PageResult<FePartnerTerminalStore> selectPage(int pageNum, int pageSize, FePartnerTerminalStoreQuery query,
                                                             List<Long> scopePartnerIds) {
            List<FePartnerTerminalStore> alive = new ArrayList<>();
            for (FePartnerTerminalStore o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(o.getPartnerId())) {
                    continue;
                }
                if (query != null && query.getPartnerId() != null && !query.getPartnerId().equals(o.getPartnerId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public List<FePartnerTerminalStore> selectByPartnerId(Long partnerId) {
            List<FePartnerTerminalStore> out = new ArrayList<>();
            for (FePartnerTerminalStore o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && partnerId.equals(o.getPartnerId())) {
                    out.add(copy(o));
                }
            }
            return out;
        }

        @Override
        public int update(FePartnerTerminalStore entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerTerminalStore stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerTerminalStore next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerTerminalStore copy(FePartnerTerminalStore s) {
            FePartnerTerminalStore d = new FePartnerTerminalStore();
            d.setId(s.getId());
            d.setStoreNo(s.getStoreNo());
            d.setName(s.getName());
            d.setPartnerId(s.getPartnerId());
            d.setRegion(s.getRegion());
            d.setCity(s.getCity());
            d.setType(s.getType());
            d.setStatus(s.getStatus());
            d.setCoveredSkus(s.getCoveredSkus());
            d.setTargetSkus(s.getTargetSkus());
            d.setLines(s.getLines());
            d.setOpenedAt(s.getOpenedAt());
            d.setLastOrderAt(s.getLastOrderAt());
            d.setCloseReason(s.getCloseReason());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakeSelloutOrderRepository implements FePartnerSelloutOrderRepository {
        private final Map<Long, FePartnerSelloutOrder> rows = new LinkedHashMap<>();
        private long idSeq = 500L;

        @Override
        public FePartnerSelloutOrder selectById(Long id) {
            FePartnerSelloutOrder o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public PageResult<FePartnerSelloutOrder> selectPage(int pageNum, int pageSize, FePartnerSelloutOrderQuery query,
                                                            List<Long> scopePartnerIds) {
            List<FePartnerSelloutOrder> alive = new ArrayList<>();
            for (FePartnerSelloutOrder o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(o.getPartnerId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public long countAll() {
            return rows.values().stream().filter(o -> !"1".equals(o.getDelFlag())).count();
        }

        @Override
        public Long insert(FePartnerSelloutOrder entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSelloutOrder entity) {
            FePartnerSelloutOrder stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSelloutOrder next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerSelloutOrder copy(FePartnerSelloutOrder s) {
            FePartnerSelloutOrder d = new FePartnerSelloutOrder();
            d.setId(s.getId());
            d.setOrderNo(s.getOrderNo());
            d.setPartnerId(s.getPartnerId());
            d.setStoreId(s.getStoreId());
            d.setSku(s.getSku());
            d.setLine(s.getLine());
            d.setQty(s.getQty());
            d.setAmount(s.getAmount());
            d.setOrderDate(s.getOrderDate());
            d.setStatus(s.getStatus());
            d.setReturnReason(s.getReturnReason());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakePosMonthlyRepository implements FePartnerPosMonthlyRepository {
        private final Map<Long, FePartnerPosMonthly> rows = new LinkedHashMap<>();
        private long idSeq = 600L;
        boolean failNextUpdate;

        @Override
        public FePartnerPosMonthly selectById(Long id) {
            FePartnerPosMonthly o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public PageResult<FePartnerPosMonthly> selectPage(int pageNum, int pageSize, FePartnerPosMonthlyQuery query,
                                                          List<Long> scopePartnerIds) {
            List<FePartnerPosMonthly> alive = new ArrayList<>();
            for (FePartnerPosMonthly o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(o.getPartnerId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerPosMonthly selectByPartnerIdAndMonth(Long partnerId, String month) {
            for (FePartnerPosMonthly o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && partnerId.equals(o.getPartnerId()) && month.equals(o.getMonth())) {
                    return copy(o);
                }
            }
            return null;
        }

        @Override
        public Long insert(FePartnerPosMonthly entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPosMonthly entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPosMonthly stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPosMonthly next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerPosMonthly copy(FePartnerPosMonthly s) {
            FePartnerPosMonthly d = new FePartnerPosMonthly();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setMonth(s.getMonth());
            d.setSellIn(s.getSellIn());
            d.setSellOut(s.getSellOut());
            d.setReturns(s.getReturns());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakePriceItemRepository implements FePartnerPriceItemRepository {
        private final Map<String, FePartnerPriceItem> bySku = new LinkedHashMap<>();

        void seedSku(String sku) {
            FePartnerPriceItem p = new FePartnerPriceItem();
            p.setSku(sku);
            p.setProduct("产品" + sku);
            p.setDelFlag("0");
            p.setVersion(1);
            bySku.put(sku, p);
        }

        @Override
        public FePartnerPriceItem selectBySku(String sku) {
            FePartnerPriceItem p = bySku.get(sku);
            return p == null || "1".equals(p.getDelFlag()) ? null : p;
        }

        @Override
        public FePartnerPriceItem selectById(Long id) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public PageResult<FePartnerPriceItem> selectPage(int pageNum, int pageSize,
                                                         org.flowengine.partner.domain.query.FePartnerPriceItemQuery query) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public long countBySku(String sku) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public List<FePartnerPriceItem> selectAll() {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public Long insert(FePartnerPriceItem entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public int update(FePartnerPriceItem entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }
    }

    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void seed(Long id, Long ownerId, Long deptId) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setShortName("简称" + id);
            p.setStatus("qualified");
            p.setOwnerId(ownerId);
            p.setOwnerName("归属人" + ownerId);
            p.setDeptId(deptId);
            p.setDeptName("部门" + deptId);
            p.setDelFlag("0");
            p.setVersion(1);
            rows.put(id, p);
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner p = rows.get(id);
            return p == null || "1".equals(p.getDelFlag()) ? null : p;
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            if (ids == null || ids.isEmpty()) {
                return List.of();
            }
            List<FePartner> out = new ArrayList<>();
            for (Long id : ids) {
                FePartner p = selectById(id);
                if (p != null) {
                    out.add(p);
                }
            }
            return out;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            List<Long> out = new ArrayList<>();
            for (FePartner p : rows.values()) {
                if ("1".equals(p.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(p.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(p.getDeptId())) {
                    continue;
                }
                out.add(p.getId());
            }
            return out;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("本测试未触及");
        }
    }
}