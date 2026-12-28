package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua（集成者接线：STUDIO-AI-08 编排端口 × STUDIO-AI-11 严格校验）
 * 验证 StrictGenerationValidatorAdapter 把 AI-11 规则接入生成编排，且合法样本与 UI Document v2 编译一致。
 */
@Tag("local")
class StrictGenerationValidatorAdapterTest {

    private final StrictGenerationValidatorAdapter adapter = new StrictGenerationValidatorAdapter();
    private final DefaultGenerationValidatorAdapter legacy = new DefaultGenerationValidatorAdapter();

    private static List<AiGeneratedNode> nodesOf(String content) {
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse(content);
        assertTrue(parsed.ok(), "测试输入必须可被解析");
        return parsed.nodes();
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    @Test
    void validNodesCompileToUiDocumentV2() {
        List<AiGeneratedNode> nodes = nodesOf(GenerationTestSupport.VALID_CONTENT);

        GenerationValidationOutcome strict = adapter.compileAndValidate(nodes);
        GenerationValidationOutcome legacyOutcome = legacy.compileAndValidate(nodes);

        assertTrue(strict.ok(), () -> "合法样本应通过严格校验，实际 issues=" + strict.issues());
        assertTrue(legacyOutcome.ok(), "合法样本在默认适配器下也应通过");
        assertEquals(2, strict.normalizedNodes().size());
        assertNotNull(strict.compiledDocument());
        assertEquals(2, strict.compiledDocument().path("nodes").size());
        assertEquals("订单管理", strict.normalizedNodes().get(0).props().get("text"));
    }

    @Test
    void emptyNodesRejected() {
        GenerationValidationOutcome outcome = adapter.compileAndValidate(List.of());
        assertFalse(outcome.ok());
        assertEquals("EMPTY_NODES", outcome.issues().get(0).code());
    }

    @Test
    void scriptInjectionIsRejectedByStrictRules() {
        // 解析器本身会先拦截含 <script> 的原始输出；此处直接构造节点验证 AI-11 严格校验层也能拦截
        assertFalse(GenerationOutputParser.parse(GenerationTestSupport.UNSAFE_CONTENT).ok(),
                "解析器应已拦截含 <script> 的原始输出");
        AiGeneratedNode unsafe = new AiGeneratedNode("n_x", "text", null, "坏节点",
                0, 0, 100, 20, 0, Map.of(), mapOf("text", "<script>alert(1)</script>"));
        GenerationValidationOutcome outcome = adapter.compileAndValidate(List.of(unsafe));
        assertFalse(outcome.ok(), "含 <script> 的模型输出必须被 AI-11 严格校验拦截");
        assertFalse(outcome.issues().isEmpty());
    }

    @Test
    void negativeCoordinatesAreRejected() {
        AiGeneratedNode node = new AiGeneratedNode("n_neg", "text", null, "标题",
                -12, 0, 200, 40, 0, Map.of(), mapOf("text", "内容"));

        GenerationValidationOutcome outcome = adapter.compileAndValidate(List.of(node));
        assertFalse(outcome.ok(), "负坐标应被 AI-11 几何规则拦截");
        assertFalse(outcome.issues().isEmpty());
    }

    @Test
    void chartOptionWithFunctionStringIsRejected() {
        Map<String, Object> option = mapOf(
                "xAxis", mapOf("type", "category", "data", List.of("A", "B")),
                "yAxis", mapOf("type", "value"),
                "series", List.of(mapOf("type", "bar",
                        "data", List.of(1, 2),
                        "label", mapOf("formatter", "function(){return 'x'}"))));
        AiGeneratedNode chart = new AiGeneratedNode("n_chart", "chart", null, "图表",
                0, 0, 480, 300, 0, Map.of(), mapOf("chartType", "bar", "option", option));

        GenerationValidationOutcome outcome = adapter.compileAndValidate(List.of(chart));
        assertFalse(outcome.ok(), "ECharts option 含函数字符串必须被 AI-11 白名单拦截");
        assertFalse(outcome.issues().isEmpty());
    }

    @Test
    void unknownPropsAreStrippedDeterministically() {
        // text 组件 propsSchema 仅登记已知字段；bogusProp 不应进入归一化结果
        AiGeneratedNode node = new AiGeneratedNode("n_text", "text", null, "标题",
                10, 10, 200, 40, 0, Map.of(), mapOf("text", "内容", "bogusProp", "x"));

        GenerationValidationOutcome outcome = adapter.compileAndValidate(List.of(node));
        assertTrue(outcome.ok(), () -> "未知 props 应被确定性剥离而非阻断，实际 issues=" + outcome.issues());
        assertEquals(1, outcome.normalizedNodes().size());
        assertNull(outcome.normalizedNodes().get(0).props().get("bogusProp"));
        assertEquals("内容", outcome.normalizedNodes().get(0).props().get("text"));
    }
}
