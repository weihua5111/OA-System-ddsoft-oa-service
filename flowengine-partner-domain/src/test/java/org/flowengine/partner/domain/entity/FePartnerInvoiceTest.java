package org.flowengine.partner.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.enums.PartnerInvoiceStatusEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 发票实体的领域规则测试。
 *
 * <p>单价缺省（resolveUnitPrice）、税率必填（requireTaxRate）与通用桥接状态映射
 * （bridgeInvoiceStatus）原为结算应用服务私有方法，搬进实体后本测试锁住
 * 行为与文案与搬迁前逐字一致（桥接映射是 demo 口径，改档等于改前端展示）。
 */
@Tag("dev")
class FePartnerInvoiceTest {

    // ---------- resolveUnitPrice ----------

    @Test
    void 单价优先于旧字段price() {
        assertEquals(new BigDecimal("5"),
                FePartnerInvoice.resolveUnitPrice(new BigDecimal("5"), new BigDecimal("9")));
    }

    @Test
    void 单价缺失回落price() {
        assertEquals(new BigDecimal("9"),
                FePartnerInvoice.resolveUnitPrice(null, new BigDecimal("9")));
    }

    @Test
    void 两者均缺按零() {
        assertEquals(BigDecimal.ZERO, FePartnerInvoice.resolveUnitPrice(null, null));
    }

    @Test
    void 单价为零不回落price() {
        // 0 是显式入参而不是缺失，不能回落到 price
        assertEquals(BigDecimal.ZERO,
                FePartnerInvoice.resolveUnitPrice(BigDecimal.ZERO, new BigDecimal("9")));
    }

    // ---------- requireTaxRate ----------

    @Test
    void 税率缺失拒绝且与结算PO同一文案() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerInvoice.requireTaxRate(null));
        assertEquals("请填写税率", ex.getMessage());
        assertEquals(assertThrows(ServiceException.class,
                        () -> FePartnerSettlementPo.requireTaxRate(null)).getMessage(),
                ex.getMessage());
    }

    @Test
    void 税率非空原样返回() {
        BigDecimal rate = new BigDecimal("0.06");
        assertSame(rate, FePartnerInvoice.requireTaxRate(rate));
    }

    // ---------- bridgeInvoiceStatus ----------

    @Test
    void 待匹配桥接为registered() {
        assertEquals("registered", new FePartnerInvoice()
                .setStatus(PartnerInvoiceStatusEnum.PENDING.getCode()).bridgeInvoiceStatus());
    }

    @Test
    void 已匹配已挂账已付款均桥接为matched() {
        for (PartnerInvoiceStatusEnum status : new PartnerInvoiceStatusEnum[]{
                PartnerInvoiceStatusEnum.MATCHED, PartnerInvoiceStatusEnum.POSTED, PartnerInvoiceStatusEnum.PAID}) {
            assertEquals("matched", new FePartnerInvoice().setStatus(status.getCode()).bridgeInvoiceStatus());
        }
    }

    @Test
    void 差异与退票桥接为mismatched() {
        assertEquals("mismatched", new FePartnerInvoice()
                .setStatus(PartnerInvoiceStatusEnum.DIFF.getCode()).bridgeInvoiceStatus());
        assertEquals("mismatched", new FePartnerInvoice()
                .setStatus(PartnerInvoiceStatusEnum.RETURNED.getCode()).bridgeInvoiceStatus());
    }

    @Test
    void 未知或null状态兜底mismatched() {
        assertEquals("mismatched", new FePartnerInvoice().setStatus("unknown").bridgeInvoiceStatus());
        assertEquals("mismatched", new FePartnerInvoice().setStatus(null).bridgeInvoiceStatus());
    }
}