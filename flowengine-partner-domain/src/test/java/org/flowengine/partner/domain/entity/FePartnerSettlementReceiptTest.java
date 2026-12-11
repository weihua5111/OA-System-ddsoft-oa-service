package org.flowengine.partner.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 结算收货单参考实体的领域规则测试。
 *
 * <p>收货量价校验原为结算应用服务私有 validateReferenceNumbers（文案由调用方传入），
 * 搬进实体后文案固定为收货单口径。本测试锁住行为与文案与搬迁前逐字一致。
 */
@Tag("dev")
class FePartnerSettlementReceiptTest {

    @Test
    void 量价均为null视为未填跳过() {
        assertDoesNotThrow(() -> FePartnerSettlementReceipt.validateReferenceNumbers(null, null));
    }

    @Test
    void 量价为零或正数通过() {
        assertDoesNotThrow(() -> FePartnerSettlementReceipt.validateReferenceNumbers(BigDecimal.ZERO, BigDecimal.ZERO));
        assertDoesNotThrow(() -> FePartnerSettlementReceipt.validateReferenceNumbers(
                new BigDecimal("8"), new BigDecimal("1.2")));
    }

    @Test
    void 实收数量为负拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementReceipt.validateReferenceNumbers(new BigDecimal("-1"), null));
        assertEquals("实收数量不能为负", ex.getMessage());
    }

    @Test
    void 验收单价为负拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementReceipt.validateReferenceNumbers(null, new BigDecimal("-0.5")));
        assertEquals("验收单价不能为负", ex.getMessage());
    }

    @Test
    void 量价均为负先报数量文案() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FePartnerSettlementReceipt.validateReferenceNumbers(new BigDecimal("-1"), new BigDecimal("-1")));
        assertEquals("实收数量不能为负", ex.getMessage());
    }

    @Test
    void 单项校验null跳过负数拒绝() {
        assertDoesNotThrow(() -> FePartnerSettlementReceipt.requireNonNegativeQty(null));
        assertDoesNotThrow(() -> FePartnerSettlementReceipt.requireNonNegativeUnitPrice(null));
        assertEquals("实收数量不能为负",
                assertThrows(ServiceException.class,
                        () -> FePartnerSettlementReceipt.requireNonNegativeQty(new BigDecimal("-0.0001"))).getMessage());
        assertEquals("验收单价不能为负",
                assertThrows(ServiceException.class,
                        () -> FePartnerSettlementReceipt.requireNonNegativeUnitPrice(new BigDecimal("-0.0001"))).getMessage());
    }
}