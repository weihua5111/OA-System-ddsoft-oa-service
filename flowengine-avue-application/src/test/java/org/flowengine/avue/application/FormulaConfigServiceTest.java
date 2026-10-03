package org.flowengine.avue.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 20261003-chenweihua：G4 公式/汇总运行时配置装配服务测试
 * <p>
 * 意图：钉死「option_json 里挂公式/汇总扩展位 → 解析为运行时配置」的契约——
 * 无配置、配置 JSON 损坏、configId 非法一律降级为空配置（列表查询不能因为
 * 公式配置损坏而整体不可用）；有配置时必须按列正确解析出公式列与汇总列。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FormulaConfigServiceTest {

    @Mock
    private AvueConfigRepository configRepository;

    /** ObjectMapper 用真实例，显式 new 被测类避免 @InjectMocks 注入歧义 */
    private FormulaConfigService service;

    @BeforeEach
    void setUp() {
        service = new FormulaConfigService(configRepository, new ObjectMapper());
    }

    @Test
    void parsesFormulaAndSummaryFromOptionJson() {
        AvueConfig config = new AvueConfig();
        config.setOptionJson("{\"column\":["
                + "{\"prop\":\"amount\",\"formula\":{\"expression\":\"price * quantity\",\"materialized\":true},\"summary\":\"sum\"},"
                + "{\"prop\":\"name\"}]}");
        when(configRepository.selectById(1L)).thenReturn(config);

        FormulaConfigService.RuntimeConfig rc = service.resolve("1");
        assertEquals(1, rc.formulas().size(), "公式列应只有配置了 formula 扩展位的列");
        assertEquals("amount", rc.formulas().get(0).prop());
        assertEquals("price * quantity", rc.formulas().get(0).expression());
        assertTrue(rc.formulas().get(0).materialized());
        assertEquals(1, rc.summaries().size(), "汇总列应只有配置了 summary 扩展位的列");
        assertEquals("sum", rc.summaries().get(0).func());
    }

    @Test
    void configWithoutOptionJsonYieldsEmpty() {
        when(configRepository.selectById(1L)).thenReturn(new AvueConfig());
        FormulaConfigService.RuntimeConfig rc = service.resolve("1");
        assertEquals(0, rc.formulas().size());
        assertEquals(0, rc.summaries().size());
    }

    @Test
    void missingConfigYieldsEmpty() {
        when(configRepository.selectById(1L)).thenReturn(null);
        assertSame(FormulaConfigService.RuntimeConfig.EMPTY, service.resolve("1"));
    }

    @Test
    void corruptOptionJsonYieldsEmpty() {
        AvueConfig config = new AvueConfig();
        config.setOptionJson("{not-json");
        when(configRepository.selectById(1L)).thenReturn(config);
        FormulaConfigService.RuntimeConfig rc = service.resolve("1");
        assertEquals(0, rc.formulas().size(), "配置损坏不能拖垮列表查询");
        assertEquals(0, rc.summaries().size());
    }

    @Test
    void blankConfigIdYieldsEmpty() {
        assertSame(FormulaConfigService.RuntimeConfig.EMPTY, service.resolve("  "));
        assertSame(FormulaConfigService.RuntimeConfig.EMPTY, service.resolve("abc"));
    }
}