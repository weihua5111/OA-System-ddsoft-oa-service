package org.flowengine.partner.domain.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 质检记录实体的领域规则测试。
 *
 * <p>合格率派生（passRate，原履约应用服务私有 qcPassRate）搬进实体后，
 * 本测试锁住派生口径与搬迁前逐字一致：4 位小数 HALF_UP、检验数缺失或 ≤0 按 0、
 * 不合格数缺失按 0（不做钳位——越界数据由创建校验拦截，派生只如实计算）。
 */
@Tag("dev")
class FePartnerQualityCheckTest {

    @Test
    void 检验数缺失合格率按零且保留四位小数() {
        assertEquals(new BigDecimal("0.0000"), new FePartnerQualityCheck().passRate());
    }

    @Test
    void 检验数为零或负数合格率按零() {
        assertEquals(new BigDecimal("0.0000"), new FePartnerQualityCheck()
                .setInspectedQty(BigDecimal.ZERO).setDefectQty(BigDecimal.ONE).passRate());
        assertEquals(new BigDecimal("0.0000"), new FePartnerQualityCheck()
                .setInspectedQty(new BigDecimal("-5")).passRate());
    }

    @Test
    void 合格率按检验数减不合格数除以检验数() {
        assertEquals(new BigDecimal("0.9700"), new FePartnerQualityCheck()
                .setInspectedQty(new BigDecimal("100")).setDefectQty(new BigDecimal("3")).passRate());
    }

    @Test
    void 合格率按四位小数HALF_UP舍入() {
        // (3-1)/3 = 0.66666... → 0.6667
        assertEquals(new BigDecimal("0.6667"), new FePartnerQualityCheck()
                .setInspectedQty(new BigDecimal("3")).setDefectQty(BigDecimal.ONE).passRate());
    }

    @Test
    void 不合格数缺失按零即全合格() {
        assertEquals(new BigDecimal("1.0000"), new FePartnerQualityCheck()
                .setInspectedQty(new BigDecimal("10")).passRate());
    }

    @Test
    void 不合格数大于检验数如实派生负值不钳位() {
        // 创建校验拦「不合格数必须在 0 与检验数量之间」，派生口径不重复钳位（与搬迁前一致）
        assertEquals(new BigDecimal("-0.2000"), new FePartnerQualityCheck()
                .setInspectedQty(new BigDecimal("10")).setDefectQty(new BigDecimal("12")).passRate());
    }
}