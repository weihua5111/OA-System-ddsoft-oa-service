package org.flowengine.partner.domain.entity;

import org.flowengine.partner.domain.enums.PartnerOrderStatusEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 采购订单实体的领域规则测试。
 *
 * <p>订单行金额求和（sumAmount，4 位小数 HALF_UP）与通用桥接状态映射（bridgeOrderStatus）
 * 原为履约应用服务私有方法，搬进实体后本测试锁住行为与搬迁前逐字一致
 * （含缺 amount 按 0、未知状态兜底 closed 的边界口径）。
 */
@Tag("dev")
class FePartnerPurchaseOrderTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private ArrayNode items(double... amounts) {
        ArrayNode array = JSON.createArrayNode();
        for (double amount : amounts) {
            ObjectNode node = array.addObject();
            node.put("amount", amount);
        }
        return array;
    }

    // ---------- sumAmount ----------

    @Test
    void 空订单行求和为零且保留四位小数() {
        assertEquals(new BigDecimal("0.0000"), FePartnerPurchaseOrder.sumAmount(JSON.createArrayNode()));
    }

    @Test
    void 多行金额求和() {
        assertEquals(new BigDecimal("3.2346"), FePartnerPurchaseOrder.sumAmount(items(1.23456, 2.0)));
    }

    @Test
    void 缺amount的行按零计() {
        ArrayNode array = items(1.5);
        array.addObject().put("sku", "SKU-1");
        assertEquals(new BigDecimal("1.5000"), FePartnerPurchaseOrder.sumAmount(array));
    }

    @Test
    void 求和按四位小数HALF_UP舍入() {
        assertEquals(new BigDecimal("0.0001"), FePartnerPurchaseOrder.sumAmount(items(0.00005)));
        assertEquals(new BigDecimal("0.0000"), FePartnerPurchaseOrder.sumAmount(items(0.00004)));
    }

    // ---------- bridgeOrderStatus ----------

    @Test
    void 草稿桥接为pending() {
        assertEquals("pending", new FePartnerPurchaseOrder()
                .setStatus(PartnerOrderStatusEnum.DRAFT.getCode()).bridgeOrderStatus());
    }

    @Test
    void 已确认生产中已发运均桥接为confirmed() {
        for (PartnerOrderStatusEnum status : new PartnerOrderStatusEnum[]{
                PartnerOrderStatusEnum.CONFIRMED, PartnerOrderStatusEnum.PRODUCING, PartnerOrderStatusEnum.SHIPPED}) {
            assertEquals("confirmed", new FePartnerPurchaseOrder().setStatus(status.getCode()).bridgeOrderStatus());
        }
    }

    @Test
    void 部分收货桥接为partial() {
        assertEquals("partial", new FePartnerPurchaseOrder()
                .setStatus(PartnerOrderStatusEnum.PARTIAL_RECEIVED.getCode()).bridgeOrderStatus());
    }

    @Test
    void 已收货桥接为completed() {
        assertEquals("completed", new FePartnerPurchaseOrder()
                .setStatus(PartnerOrderStatusEnum.RECEIVED.getCode()).bridgeOrderStatus());
    }

    @Test
    void 关闭取消及未知状态兜底closed() {
        assertEquals("closed", new FePartnerPurchaseOrder()
                .setStatus(PartnerOrderStatusEnum.CLOSED.getCode()).bridgeOrderStatus());
        assertEquals("closed", new FePartnerPurchaseOrder()
                .setStatus(PartnerOrderStatusEnum.CANCELLED.getCode()).bridgeOrderStatus());
        assertEquals("closed", new FePartnerPurchaseOrder().setStatus("unknown").bridgeOrderStatus());
        assertEquals("closed", new FePartnerPurchaseOrder().setStatus(null).bridgeOrderStatus());
    }
}