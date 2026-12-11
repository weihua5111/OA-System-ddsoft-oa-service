package org.flowengine.partner.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.enums.PartnerSourceEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 伙伴主档实体的领域规则测试。
 *
 * <p>状态/来源枚举校验（validateStatusAndSource）与风险评分归一（normalizeRiskScore）
 * 原为主档应用服务私有方法，搬进实体后本测试锁住校验顺序、边界与文案与搬迁前逐字一致。
 */
@Tag("dev")
class FePartnerTest {

    private FePartner partner() {
        return new FePartner()
                .setStatus(PartnerStatusEnum.QUALIFIED.getCode())
                .setSource(PartnerSourceEnum.MANUAL.getCode());
    }

    // ---------- validateStatusAndSource ----------

    @Test
    void 状态与来源合法时通过() {
        assertDoesNotThrow(() -> partner().validateStatusAndSource());
    }

    @Test
    void 状态非法拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> partner().setStatus("bogus").validateStatusAndSource());
        assertEquals("状态取值非法：bogus", ex.getMessage());
    }

    @Test
    void 来源非法拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> partner().setSource("bogus").validateStatusAndSource());
        assertEquals("来源取值非法：bogus", ex.getMessage());
    }

    @Test
    void 两者均非法先报状态文案() {
        // 校验顺序：先状态后来源，与搬迁前一致
        ServiceException ex = assertThrows(ServiceException.class,
                () -> partner().setStatus("bad").setSource("bad").validateStatusAndSource());
        assertEquals("状态取值非法：bad", ex.getMessage());
    }

    @Test
    void 状态为null按非法拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> partner().setStatus(null).validateStatusAndSource());
        assertEquals("状态取值非法：null", ex.getMessage());
    }

    // ---------- normalizeRiskScore ----------

    @Test
    void 评分缺失取默认值() {
        assertEquals(60, FePartner.normalizeRiskScore(null, 60));
    }

    @Test
    void 评分与默认值均缺失按零() {
        assertEquals(0, FePartner.normalizeRiskScore(null, null));
    }

    @Test
    void 边界零与一百通过() {
        assertEquals(0, FePartner.normalizeRiskScore(0, null));
        assertEquals(100, FePartner.normalizeRiskScore(100, null));
    }

    @Test
    void 评分越界拒绝且文案一致() {
        assertEquals("风险评分必须在 0 ~ 100 之间",
                assertThrows(ServiceException.class,
                        () -> FePartner.normalizeRiskScore(-1, null)).getMessage());
        assertEquals("风险评分必须在 0 ~ 100 之间",
                assertThrows(ServiceException.class,
                        () -> FePartner.normalizeRiskScore(101, null)).getMessage());
    }

    @Test
    void 评分非空时不取默认值() {
        assertEquals(30, FePartner.normalizeRiskScore(30, 90));
    }
}