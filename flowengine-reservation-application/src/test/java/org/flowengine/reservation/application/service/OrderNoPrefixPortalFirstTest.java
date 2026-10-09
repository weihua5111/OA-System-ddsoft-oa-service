package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.repository.FeRsvDispatchRuleRepository;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.flowengine.reservation.infrastructure.gateway.DefaultServiceConfigGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 单号前缀取值：门户 default_config.noPrefix 优先，其次形态默认。
 *
 * <p>20261009-audit：{@code DefaultServiceConfigGateway#load} 原先硬取
 * {@code bizForm.getOrderNoPrefix()}，即五形态写死在枚举里的 RSV/ENR/WO/RP/OS。
 * 门户表里的 {@code default_config.noPrefix} 从来没被读过——运营在后台把前缀改成
 * {@code YYZC}，单号仍打出 RSV，改了不生效。而 {@code BizFormEnum} 与
 * {@code ServiceBookingProfile} 的注释都写着「二者取其一，门户优先」，
 * 注释承诺的口径没有兑现。
 */
@Tag("dev")
@DisplayName("单号前缀：门户 default_config 优先于形态默认")
class OrderNoPrefixPortalFirstTest {

    private static final Long SERVICE_ID = 990010L;
    private static final Long PORTAL_ID = 880010L;

    private FeRsvPortalRepository portalRepository;
    private DefaultServiceConfigGateway gateway;

    @BeforeEach
    void setUp() {
        FeRsvServiceRepository serviceRepository = mock(FeRsvServiceRepository.class);
        portalRepository = mock(FeRsvPortalRepository.class);
        FeRsvServiceRuleRepository ruleRepository = mock(FeRsvServiceRuleRepository.class);
        FeRsvDispatchRuleRepository dispatchRuleRepository = mock(FeRsvDispatchRuleRepository.class);

        when(serviceRepository.selectById(SERVICE_ID)).thenReturn(new FeRsvService()
            .setId(SERVICE_ID)
            .setName("测试服务")
            .setBizForm(BizFormEnum.BOOKING.getCode())
            .setPortalId(PORTAL_ID));
        when(ruleRepository.resolveEffective(anyLong(), org.mockito.ArgumentMatchers.any()))
            .thenReturn(null);

        gateway = new DefaultServiceConfigGateway(serviceRepository, ruleRepository,
            dispatchRuleRepository, portalRepository, new ObjectMapper());
    }

    @Test
    @DisplayName("门户配了 noPrefix 时用门户的值，不用形态默认值")
    void portalPrefixOverridesBizFormDefault() throws Exception {
        when(portalRepository.selectById(PORTAL_ID)).thenReturn(portalWithPrefix("YYZC"));

        ServiceBookingProfile profile = gateway.load(SERVICE_ID);

        assertEquals("YYZC", profile.getOrderNoPrefix(),
            "门户 default_config 配了前缀就该用它的，改了后台配置却仍打出形态默认前缀");
    }

    @Test
    @DisplayName("门户未配 noPrefix 时回落到形态默认值")
    void fallsBackToBizFormPrefixWhenPortalUnset() throws Exception {
        when(portalRepository.selectById(PORTAL_ID)).thenReturn(portalWithPrefix(null));

        ServiceBookingProfile profile = gateway.load(SERVICE_ID);

        assertEquals(BizFormEnum.BOOKING.getOrderNoPrefix(), profile.getOrderNoPrefix(),
            "门户未配前缀时应回落到形态默认，而不是变成空串——空前缀会让单号失去可读性");
    }

    @Test
    @DisplayName("门户不存在时回落到形态默认值")
    void fallsBackToBizFormPrefixWhenPortalMissing() {
        when(portalRepository.selectById(PORTAL_ID)).thenReturn(null);

        ServiceBookingProfile profile = gateway.load(SERVICE_ID);

        assertEquals(BizFormEnum.BOOKING.getOrderNoPrefix(), profile.getOrderNoPrefix(),
            "门户查不到时不能让单号前缀变空");
    }

    @Test
    @DisplayName("门户 default_config 内容损坏时回落到形态默认值，不让下单失败")
    void brokenDefaultConfigDegradesToBizFormPrefix() {
        when(portalRepository.selectById(PORTAL_ID)).thenReturn(portal().setDefaultConfig("{不是合法JSON"));

        ServiceBookingProfile profile = gateway.load(SERVICE_ID);

        assertEquals(BizFormEnum.BOOKING.getOrderNoPrefix(), profile.getOrderNoPrefix(),
            "配置数据坏掉时让页面少个前缀仍可用，好过整个下单 500");
    }

    /** 构造只带 default_config 的门户实体，本用例只关心前缀这一个键 */
    private FeRsvPortal portal() {
        FeRsvPortal portal = new FeRsvPortal();
        portal.setId(PORTAL_ID);
        portal.setPortalKey("booking");
        portal.setBizForm(BizFormEnum.BOOKING.getCode());
        return portal;
    }

    /**
     * 带指定前缀的门户。
     *
     * @param prefix null 表示该门户未配noPrefix 键，模拟「运营没配」
     */
    private FeRsvPortal portalWithPrefix(String prefix) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode node = prefix == null
            ? mapper.createObjectNode()
            : mapper.createObjectNode().put("noPrefix", prefix);
        return portal().setDefaultConfig(mapper.writeValueAsString(node));
    }
}
