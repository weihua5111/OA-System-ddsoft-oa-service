package org.flowengine.partner.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 结算采购订单参考实体的领域规则测试。
 *
 * <p>量价非负校验与税率必填原为结算应用服务私有方法（validateReferenceNumbers/requireTaxRate），
 * 搬进实体后本测试锁住行为与文案逐字一致——前端可能按文案提示，改字等于改对外表现。
 */
@Tag("dev")
class FePartnerSettlementPoTest {

    // ---------- validateReferenceNumbers ----------

    @Test
    void 量价均为null视为未填跳过() {
        assertDoesNotThrow(() -> FePartnerSettlementPo.validateReferenceNumbers(null, null));
    }

    @Test
    void 量价为零或正数通过() {
        assertDoesNotThrow(() -> FePartnerSettlementPo.validateReferenceNumbers(BigDecimal.ZERO, BigDecimal.ZERO));
        assertDoesNotThrow(() -> FePartnerSettlementPo.validateReferenceNumbers(
                new BigDecimal("10"), new BigDecimal("0.5")));
    }

    @Test
    void 采购数量为负拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementPo.validateReferenceNumbers(new BigDecimal("-1"), null));
        assertEquals("采购数量不能为负", ex.getMessage());
    }

    @Test
    void 采购单价为负拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementPo.validateReferenceNumbers(null, new BigDecimal("-0.01")));
        assertEquals("采购单价不能为负", ex.getMessage());
    }

    @Test
    void 量价均为负先报数量文案() {
        // 校验顺序：先数量后单价，与搬迁前 validateReferenceNumbers 一致
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementPo.validateReferenceNumbers(new BigDecimal("-1"), new BigDecimal("-1")));
        assertEquals("采购数量不能为负", ex.getMessage());
    }

    @Test
    void 单项校验null跳过负数拒绝() {
        assertDoesNotThrow(() -> FePartnerSettlementPo.requireNonNegativeQty(null));
        assertDoesNotThrow(() -> FePartnerSettlementPo.requireNonNegativeUnitPrice(null));
        assertEquals("采购数量不能为负",
                assertThrows(ServiceException.class,
                        () -> FePartnerSettlementPo.requireNonNegativeQty(new BigDecimal("-0.0001"))).getMessage());
        assertEquals("采购单价不能为负",
                assertThrows(ServiceException.class,
                        () -> FePartnerSettlementPo.requireNonNegativeUnitPrice(new BigDecimal("-0.0001"))).getMessage());
    }

    // ---------- requireTaxRate ----------

    @Test
    void 税率缺失拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementPo.requireTaxRate(null));
        assertEquals("请填写税率", ex.getMessage());
    }

    @Test
    void 税率非空原样返回() {
        BigDecimal rate = new BigDecimal("0.13");
        assertSame(rate, FePartnerSettlementPo.requireTaxRate(rate));
        // 0 也是合法入参（必填校验只管 null，档位校验在应用层 SettlementCalc）
        assertSame(BigDecimal.ZERO, FePartnerSettlementPo.requireTaxRate(BigDecimal.ZERO));
    }
}