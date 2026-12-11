package org.flowengine.partner.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 订单变更申请实体的领域规则测试。
 *
 * <p>变更后数值校验（parseAfterNumber，原履约应用服务私有 parseChangeNumber）
 * 搬进实体后本测试锁住行为与文案与搬迁前逐字一致：trim 后解析、负数与非数值
 * 均报同一固定文案；after 为 null 抛 NPE 也与搬迁前一致（不做静默兜底）。
 */
@Tag("dev")
class FePartnerOrderChangeTest {

    @Test
    void 合法数值原样解析() {
        assertEquals(new BigDecimal("12.5"), new FePartnerOrderChange().setAfter("12.5").parseAfterNumber());
        assertEquals(BigDecimal.ZERO, new FePartnerOrderChange().setAfter("0").parseAfterNumber());
    }

    @Test
    void 解析前先trim() {
        assertEquals(new BigDecimal("12.5"), new FePartnerOrderChange().setAfter("  12.5  ").parseAfterNumber());
    }

    @Test
    void 负数拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> new FePartnerOrderChange().setAfter("-1").parseAfterNumber());
        assertEquals("变更后的数值无效，变更未回写订单", ex.getMessage());
    }

    @Test
    void 非数值拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> new FePartnerOrderChange().setAfter("abc").parseAfterNumber());
        assertEquals("变更后的数值无效，变更未回写订单", ex.getMessage());
    }

    @Test
    void 空白文本按非数值拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> new FePartnerOrderChange().setAfter("   ").parseAfterNumber());
        assertEquals("变更后的数值无效，变更未回写订单", ex.getMessage());
    }

    @Test
    void after为null抛NPE与搬迁前一致() {
        // applyChange 保证 after 非空；库内 null 属脏数据，搬迁前后都不静默兜底
        assertThrows(NullPointerException.class, () -> new FePartnerOrderChange().parseAfterNumber());
    }
}