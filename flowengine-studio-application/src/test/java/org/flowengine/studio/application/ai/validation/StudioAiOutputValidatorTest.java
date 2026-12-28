package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.MAPPER;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.autoLayout;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.childNode;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.doc;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.node;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.props;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.style;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.syntheticValidator;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.textNode;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocument;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocumentWith;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validator;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-11-WP1：服务端输出校验器规则样例单测（通过 / 拒绝 / 边界 + 恶意输出全部拦截）。
 */
@Tag("local")
class StudioAiOutputValidatorTest {

    private static boolean hasCode(StudioAiValidationResult result, String code) {
        return result.issues().stream().anyMatch(issue -> code.equals(issue.code()));
    }

    private static StudioAiValidationIssue firstOfCode(StudioAiValidationResult result, String code) {
        return result.issues().stream().filter(issue -> code.equals(issue.code())).findFirst().orElse(null);
    }

    private static void assertHasCode(StudioAiValidationResult result, String code) {
        assertTrue(hasCode(result, code), "期望包含错误码 " + code + "，实际 issues=" + result.issues());
    }

    private ObjectNode buttonWithHref(String href) {
        ObjectNode button = childNode("btn_1", "button", "frame_root", 10, 10, 120, 40);
        props(button, "href", href);
        return validDocumentWith(button);
    }

    @Test
    void validDocumentPassesAndEmitsValidationEvent() {
        StudioAiOutputValidator validator = validator();
        StudioAiValidationResult result = validator.validate(validDocument());
        assertTrue(result.ok(), "合法文档应通过: " + result.issues());
        assertTrue(result.errors().isEmpty());
        assertNotNull(result.normalizedDocument());
        assertEquals(2, result.normalizedDocument().get("nodes").size());
        Map<String, Object> event = result.toValidationEventData();
        assertEquals(true, event.get("ok"));
        assertTrue(event.get("errors") instanceof List<?>);
    }

    @Test
    void whitelistRequiresCatalogAndGeneratableAndCanonicalizesType() {
        StudioAiOutputValidator validator = validator();

        StudioAiValidationResult unknown = validator.validate(doc(node("n1", "does-not-exist", 0, 0, 100, 100)));
        assertFalse(unknown.ok());
        StudioAiValidationIssue unknownIssue = firstOfCode(unknown, "UNKNOWN_TYPE");
        assertNotNull(unknownIssue, unknown.issues().toString());
        assertEquals(FailureCategory.UNKNOWN_TYPE, unknownIssue.category());
        assertEquals("$.nodes[0].type", unknownIssue.path());
        assertNotNull(unknownIssue.hint());

        // connector 为 WHITEBOARD_ONLY（generatable=false）
        StudioAiValidationResult nonGeneratable = validator.validate(doc(node("n1", "connector", 0, 0, 100, 100)));
        assertFalse(nonGeneratable.ok());
        assertHasCode(nonGeneratable, "TYPE_NOT_GENERATABLE");

        // 大小写不敏感 + 归一为规范 type
        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode child = textNode("txt_1", "frame_root", 16, 16, 200, 40, "hi");
        child.put("type", "TEXT");
        StudioAiValidationResult canonical = validator.validate(doc(root, child));
        assertTrue(canonical.ok(), canonical.issues().toString());
        assertTrue(canonical.hasNormalization(StudioAiNormalization.TYPE_CANONICALIZED));
        assertEquals("text", canonical.normalizedDocument().get("nodes").get(1).get("type").textValue());

        // 缺 type
        ObjectNode missingType = node("n1", "text", 0, 0, 100, 100);
        missingType.remove("type");
        assertHasCode(validator.validate(doc(missingType)), "NODE_TYPE_REQUIRED");
    }

    @Test
    void propTypeEnumRequiredAndUnknownKeyRules() {
        StudioAiOutputValidator validator = syntheticValidator();

        // 缺必填 title + count 类型错 + mode 枚举错
        ObjectNode bad = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(bad, "count", "oops", "mode", "c");
        StudioAiValidationResult badResult = validator.validate(doc(node("root", "demo-root", 0, 0, 400, 400), bad));
        assertFalse(badResult.ok());
        assertHasCode(badResult, "PROP_REQUIRED");
        assertHasCode(badResult, "PROP_TYPE");
        assertHasCode(badResult, "PROP_ENUM");
        assertEquals(FailureCategory.PROP_REQUIRED, firstOfCode(badResult, "PROP_REQUIRED").category());
        assertEquals(FailureCategory.PROP_TYPE, firstOfCode(badResult, "PROP_TYPE").category());
        assertEquals(FailureCategory.PROP_ENUM, firstOfCode(badResult, "PROP_ENUM").category());

        // 必填空白字符串 → 质量阻断
        ObjectNode blank = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(blank, "title", "   ");
        StudioAiValidationResult blankResult = validator.validate(doc(node("root", "demo-root", 0, 0, 400, 400), blank));
        assertFalse(blankResult.ok());
        assertHasCode(blankResult, "EMPTY_REQUIRED_CONTENT");
        assertEquals(FailureCategory.QUALITY_BLOCKING, firstOfCode(blankResult, "EMPTY_REQUIRED_CONTENT").category());

        // 多种类型错误
        ObjectNode wrongTypes = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(wrongTypes, "title", "ok", "flag", "true", "list", Map.of(), "cfg", List.of());
        StudioAiValidationResult typeResult = validator.validate(doc(node("root", "demo-root", 0, 0, 400, 400), wrongTypes));
        assertFalse(typeResult.ok());
        assertTrue(typeResult.errors().stream().filter(i -> "PROP_TYPE".equals(i.code())).count() >= 3, typeResult.issues().toString());

        // 非有限 number
        ObjectNode nonFinite = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(nonFinite, "title", "ok");
        ((ObjectNode) nonFinite.get("props")).set("count", DoubleNode.valueOf(Double.NaN));
        StudioAiValidationResult nanResult = validator.validate(doc(node("root", "demo-root", 0, 0, 400, 400), nonFinite));
        assertFalse(nanResult.ok());
        assertHasCode(nanResult, "PROP_TYPE");

        // 全部合法类型通过
        ObjectNode good = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(good, "title", "订单", "count", 3, "mode", "b", "list", List.of("x"), "cfg", Map.of("k", "v"), "flag", true);
        StudioAiValidationResult goodResult = validator.validate(doc(node("root", "demo-root", 0, 0, 400, 400), good));
        assertTrue(goodResult.ok(), goodResult.issues().toString());

        // 未登记 props 键：确定性剥离 + warning 记录；恶意值仍被原始安全扫描拦截
        ObjectNode unknownProp = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(unknownProp, "title", "ok", "mystery", "x");
        StudioAiValidationResult stripped = validator.validate(doc(node("root", "demo-root", 0, 0, 400, 400), unknownProp));
        assertTrue(stripped.ok(), stripped.issues().toString());
        assertTrue(stripped.hasNormalization(StudioAiNormalization.PROP_UNKNOWN_STRIPPED));
        assertNotNull(firstOfCode(stripped, StudioAiNormalization.PROP_UNKNOWN_STRIPPED));
        assertEquals(StudioAiValidationIssue.SEVERITY_WARNING,
                firstOfCode(stripped, StudioAiNormalization.PROP_UNKNOWN_STRIPPED).severity());
        assertFalse(stripped.normalizedDocument().get("nodes").get(1).get("props").has("mystery"));

        ObjectNode maliciousUnknown = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(maliciousUnknown, "title", "ok", "mystery", "<script>alert(1)</script>");
        StudioAiValidationResult maliciousResult = validator.validate(
                doc(node("root", "demo-root", 0, 0, 400, 400), maliciousUnknown));
        assertFalse(maliciousResult.ok(), "未知键中的脚本必须被拦截");
        assertHasCode(maliciousResult, "SCRIPT_INJECTION");
        assertFalse(maliciousResult.normalizedDocument().get("nodes").get(1).get("props").has("mystery"));
    }

    @Test
    void geometryMustBeFiniteNonNegativeAndPositiveSize() {
        StudioAiOutputValidator validator = validator();

        String[] badFields = {"width", "height", "left", "top"};
        for (String field : badFields) {
            ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
            ObjectNode child = textNode("txt_1", "frame_root", 16, 16, 200, 40, "hi");
            if ("width".equals(field) || "height".equals(field)) {
                child.put(field, 0);
            } else {
                child.put(field, -1);
            }
            StudioAiValidationResult result = validator.validate(doc(root, child));
            assertFalse(result.ok(), field + " 非法应拒绝");
            assertHasCode(result, "GEOMETRY_INVALID");
            assertEquals(FailureCategory.GEOMETRY_INVALID, firstOfCode(result, "GEOMETRY_INVALID").category());
        }

        ObjectNode nanWidth = node("frame_root", "frame", 0, 0, 800, 600);
        ((ObjectNode) nanWidth).put("width", Double.NaN);
        assertHasCode(validator.validate(doc(nanWidth)), "GEOMETRY_INVALID");
        ObjectNode nanRotate = node("frame_root", "frame", 0, 0, 800, 600);
        nanRotate.put("rotate", Double.POSITIVE_INFINITY);
        assertHasCode(validator.validate(doc(nanRotate)), "GEOMETRY_INVALID");
        ObjectNode missingWidth = node("frame_root", "frame", 0, 0, 800, 600);
        missingWidth.remove("width");
        assertHasCode(validator.validate(doc(missingWidth)), "GEOMETRY_INVALID");

        // 边界：1x1 在 (0,0) 合法
        StudioAiValidationResult boundary = validator.validate(doc(node("frame_root", "frame", 0, 0, 1, 1)));
        assertTrue(boundary.ok(), boundary.issues().toString());
    }

    @Test
    void referenceIntegrityCycleDepthAndNodeCount() {
        StudioAiOutputValidator validator = validator();

        // 重复 id
        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode dup = textNode("txt_1", "frame_root", 16, 16, 200, 40, "a");
        ObjectNode dup2 = textNode("txt_1", "frame_root", 16, 70, 200, 40, "b");
        assertHasCode(validator.validate(doc(root, dup, dup2)), "DUPLICATE_NODE_ID");

        // 自引用
        ObjectNode self = node("a", "frame", 0, 0, 800, 600);
        self.put("parentId", "a");
        assertHasCode(validator.validate(doc(self)), "SELF_PARENT_ID");

        // 悬空 parentId
        ObjectNode dangling = node("a", "frame", 0, 0, 800, 600);
        dangling.put("parentId", "missing");
        assertHasCode(validator.validate(doc(dangling)), "DANGLING_PARENT_ID");

        // 环 a ↔ b
        ObjectNode a = node("a", "frame", 0, 0, 800, 600);
        ObjectNode b = node("b", "frame", 0, 0, 800, 600);
        a.put("parentId", "b");
        b.put("parentId", "a");
        StudioAiValidationResult cycle = validator.validate(doc(a, b));
        assertFalse(cycle.ok());
        assertHasCode(cycle, "PARENT_CYCLE");
        assertEquals(FailureCategory.GRAPH_CYCLE, firstOfCode(cycle, "PARENT_CYCLE").category());

        // 父链深度：上限 3 时 4 层拒绝，3 层通过（边界）
        StudioAiOutputValidator depthValidator = validator(
                new StudioAiValidationLimits(50, 3, 2000, 120));
        ObjectNode dRoot = node("root", "frame", 0, 0, 800, 600);
        ObjectNode dA = childNode("a", "frame", "root", 0, 0, 800, 600);
        ObjectNode dB = childNode("b", "frame", "a", 0, 0, 800, 600);
        StudioAiValidationResult depthOk = depthValidator.validate(doc(dRoot, dA, dB));
        assertTrue(depthOk.ok(), depthOk.issues().toString());
        ObjectNode dC = childNode("c", "frame", "b", 0, 0, 800, 600);
        StudioAiValidationResult depthBad = depthValidator.validate(doc(dRoot, dA, dB, dC));
        assertFalse(depthBad.ok());
        assertHasCode(depthBad, "TREE_DEPTH_EXCEEDED");

        // 嵌套 children 深度超限
        StudioAiOutputValidator shallowValidator = validator(new StudioAiValidationLimits(50, 2, 2000, 120));
        ObjectNode nRoot = node("root", "frame", 0, 0, 800, 600);
        ObjectNode nChild = node("child", "frame", 0, 0, 400, 400);
        ObjectNode nGrand = node("grand", "frame", 0, 0, 200, 200);
        nChild.putArray("children").add(nGrand);
        nRoot.putArray("children").add(nChild);
        StudioAiValidationResult nestedDepth = shallowValidator.validate(doc(nRoot));
        assertFalse(nestedDepth.ok());
        assertHasCode(nestedDepth, "TREE_DEPTH_EXCEEDED");

        // 节点数：上限 2 时 2 个通过、3 个拒绝
        StudioAiOutputValidator countValidator = validator(new StudioAiValidationLimits(2, 32, 2000, 120));
        assertTrue(countValidator.validate(validDocument()).ok());
        ObjectNode extra = textNode("txt_2", "frame_root", 16, 70, 200, 40, "第二行");
        StudioAiValidationResult over = countValidator.validate(validDocumentWith(extra));
        assertFalse(over.ok());
        assertHasCode(over, "NODE_COUNT_EXCEEDED");
        assertEquals(FailureCategory.LIMIT_EXCEEDED, firstOfCode(over, "NODE_COUNT_EXCEEDED").category());
    }

    @Test
    void textAndNameLengthLimits() {
        StudioAiOutputValidator validator = validator(new StudioAiValidationLimits(50, 32, 5, 4));

        ObjectNode ok = childNode("txt_2", "text", "frame_root", 16, 16, 200, 40);
        props(ok, "text", "12345");
        ok.put("name", "abcd");
        StudioAiValidationResult okResult = validator.validate(shortNames(validDocumentWith(ok)));
        assertTrue(okResult.ok(), okResult.issues().toString());

        ObjectNode tooLong = childNode("txt_2", "text", "frame_root", 16, 16, 200, 40);
        props(tooLong, "text", "123456");
        tooLong.put("name", "ok");
        StudioAiValidationResult tooLongResult = validator.validate(shortNames(validDocumentWith(tooLong)));
        assertFalse(tooLongResult.ok());
        StudioAiValidationIssue textIssue = firstOfCode(tooLongResult, "TEXT_TOO_LONG");
        assertNotNull(textIssue, tooLongResult.issues().toString());
        assertEquals("$.nodes[2].props.text", textIssue.path());
        assertEquals(FailureCategory.LIMIT_EXCEEDED, textIssue.category());

        ObjectNode longName = childNode("txt_2", "text", "frame_root", 16, 16, 200, 40);
        props(longName, "text", "ok");
        longName.put("name", "abcde");
        StudioAiValidationResult nameResult = validator.validate(shortNames(validDocumentWith(longName)));
        assertFalse(nameResult.ok());
        assertHasCode(nameResult, "NAME_TOO_LONG");
        assertEquals("$.nodes[2].name", firstOfCode(nameResult, "NAME_TOO_LONG").path());

        // 嵌套数组/对象中的超长文案也计入
        ObjectNode nested = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(nested, "title", "ok", "list", List.of("123456"));
        StudioAiOutputValidator synthetic = syntheticValidator(new StudioAiValidationLimits(50, 32, 5, 120));
        StudioAiValidationResult nestedResult = synthetic.validate(
                doc(node("root", "demo-root", 0, 0, 400, 400), nested));
        assertFalse(nestedResult.ok());
        assertHasCode(nestedResult, "TEXT_TOO_LONG");
    }

    @Test
    void urlWhitelistAllowsSafeAndRejectsUnsafe() {
        StudioAiOutputValidator validator = validator();

        for (String allowed : List.of(
                "https://example.com/a",
                "http://example.com",
                "/pages/home",
                "data:image/png;base64,AAAA",
                "https://example.com/a?b=1#c")) {
            StudioAiValidationResult result = validator.validate(buttonWithHref(allowed));
            assertTrue(result.ok(), "URL 应允许: " + allowed + " -> " + result.issues());
        }

        for (String rejected : List.of(
                "javascript:alert(1)",
                "vbscript:msgbox(1)",
                "data:text/html,<b>x</b>",
                "//evil.example/x.js",
                "ftp://example.com/x",
                "relative/path.html",
                "https://",
                "data:image/svg+xml;base64,PHN2Zz4=",
                "https://example.com/a b",
                "https://example.com\\@evil")) {
            StudioAiValidationResult result = validator.validate(buttonWithHref(rejected));
            assertFalse(result.ok(), "URL 应拒绝: " + rejected);
            assertTrue(hasCode(result, "UNSAFE_URL") || hasCode(result, "SCRIPT_INJECTION"),
                    "应命中 URL/脚本规则: " + rejected + " -> " + result.issues());
        }

        // 图片 src 同样受 URL 白名单约束
        ObjectNode image = childNode("img_1", "image", "frame_root", 10, 10, 100, 100);
        props(image, "src", "//cdn.evil.example/a.png");
        StudioAiValidationResult imageResult = validator.validate(validDocumentWith(image));
        assertFalse(imageResult.ok());
        assertEquals(FailureCategory.UNSAFE_URL, firstOfCode(imageResult, "UNSAFE_URL").category());
        assertEquals("$.nodes[2].props.src", firstOfCode(imageResult, "UNSAFE_URL").path());
    }

    @Test
    void scriptAndHtmlInjectionAlwaysBlocked() {
        StudioAiOutputValidator validator = validator();
        List<String> payloads = List.of(
                "<script>alert(1)</script>",
                "<img src=x onerror=alert(1)>",
                "<iframe src=//evil.example></iframe>",
                "onclick=alert(1)",
                "javascript:alert(1)",
                "data:text/html,<b>x</b>",
                "expression(alert(1))",
                "new Function('x')",
                "function(){return 1}",
                "(p) => p.value");
        for (String payload : payloads) {
            ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
            ObjectNode text = textNode("txt_1", "frame_root", 16, 16, 200, 40, payload);
            StudioAiValidationResult result = validator.validate(doc(root, text));
            assertFalse(result.ok(), "恶意文案必须拦截: " + payload);
            StudioAiValidationIssue issue = firstOfCode(result, "SCRIPT_INJECTION");
            assertNotNull(issue, "缺少 SCRIPT_INJECTION: " + payload + " -> " + result.issues());
            assertEquals(FailureCategory.SCRIPT_INJECTION, issue.category());
        }

        // 节点 name 中夹带脚本同样拦截
        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        root.put("name", "<script>alert(1)</script>");
        StudioAiValidationResult nameResult = validator.validate(doc(root));
        assertFalse(nameResult.ok());
        assertHasCode(nameResult, "SCRIPT_INJECTION");

        // 未知 props 键中的脚本在归一化剥离前被扫描并拦截
        ObjectNode form = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(form, "title", "ok", "cfg", Map.of("evil", "<script>x</script>"));
        StudioAiValidationResult nested = syntheticValidator().validate(
                doc(node("root", "demo-root", 0, 0, 400, 400), form));
        assertFalse(nested.ok());
        assertHasCode(nested, "SCRIPT_INJECTION");
    }

    @Test
    void chartOptionChannelUsesSecurityWhitelist() {
        StudioAiOutputValidator validator = validator();

        ObjectNode goodChart = childNode("chart_1", "chart", "frame_root", 10, 10, 400, 300);
        props(goodChart, "option", MAPPER.valueToTree(Map.of(
                "series", List.of(Map.of("type", "line", "data", List.of(1, 2))))));
        StudioAiValidationResult valid = validator.validate(validDocumentWith(goodChart));
        assertTrue(valid.ok(), valid.issues().toString());
        assertFalse(hasCode(valid, "CHART_OPTION_UNSAFE"));

        ObjectNode badFormatter = childNode("chart_1", "chart", "frame_root", 10, 10, 400, 300);
        props(badFormatter, "option", MAPPER.valueToTree(Map.of(
                "tooltip", Map.of("formatter", "function(){ return 1; }"),
                "series", List.of(Map.of("type", "line", "data", List.of(1))))));
        StudioAiValidationResult badResult = validator.validate(validDocumentWith(badFormatter));
        assertFalse(badResult.ok());
        StudioAiValidationIssue chartIssue = firstOfCode(badResult, "CHART_OPTION_UNSAFE");
        assertNotNull(chartIssue, badResult.issues().toString());
        assertEquals(FailureCategory.CHART_OPTION_UNSAFE, chartIssue.category());
        assertTrue(chartIssue.path().contains("props.option.tooltip.formatter"), chartIssue.path());

        ObjectNode badRenderMode = childNode("chart_1", "chart", "frame_root", 10, 10, 400, 300);
        props(badRenderMode, "echartsOption", MAPPER.valueToTree(Map.of(
                "tooltip", Map.of("renderMode", "html"),
                "series", List.of(Map.of("type", "line", "data", List.of(1))))));
        StudioAiValidationResult renderModeResult = validator.validate(validDocumentWith(badRenderMode));
        assertFalse(renderModeResult.ok());
        assertHasCode(renderModeResult, "CHART_OPTION_UNSAFE");

        ObjectNode badChannel = childNode("chart_1", "chart", "frame_root", 10, 10, 400, 300);
        props(badChannel, "chartOption", List.of());
        StudioAiValidationResult channelResult = validator.validate(validDocumentWith(badChannel));
        assertFalse(channelResult.ok());
        assertHasCode(channelResult, "CHART_OPTION_UNSAFE");

        List<StudioAiValidationIssue> direct = validator.validateChartOption(
                MAPPER.valueToTree(Map.of("series", List.of(Map.of("type", "line", "data", List.of(1))))),
                "$.option");
        assertTrue(direct.isEmpty());
        List<StudioAiValidationIssue> directBad = validator.validateChartOption(
                MAPPER.valueToTree(Map.of("tooltip", Map.of("formatter", "<script>x</script>"),
                        "series", List.of(Map.of("type", "line", "data", List.of(1))))),
                "$.option");
        assertFalse(directBad.isEmpty());
        assertTrue(directBad.stream().allMatch(i -> "CHART_OPTION_UNSAFE".equals(i.code())));
    }

    @Test
    void autoLayoutChildAbsoluteXYIsDeterministicallyStripped() {
        StudioAiOutputValidator validator = validator();

        ObjectNode root = autoLayout(node("frame_root", "frame", 0, 0, 800, 600), "vertical");
        ObjectNode child = textNode("txt_1", "frame_root", 120, 80, 200, 40, "hi");
        ObjectNode input = doc(root, child);
        StudioAiValidationResult result = validator.validate(input);

        assertTrue(result.ok(), result.issues().toString());
        assertTrue(result.hasNormalization(StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED));
        StudioAiValidationIssue warning = firstOfCode(result, StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED);
        assertNotNull(warning);
        assertEquals(StudioAiValidationIssue.SEVERITY_WARNING, warning.severity());
        assertEquals(FailureCategory.LAYOUT_CONFLICT, warning.category());
        JsonNode normalizedChild = result.normalizedDocument().get("nodes").get(1);
        assertEquals(0.0, normalizedChild.get("left").doubleValue());
        assertEquals(0.0, normalizedChild.get("top").doubleValue());
        // 输入文档不被修改
        assertEquals(120.0, input.get("nodes").get(1).get("left").doubleValue());
        assertEquals(80.0, input.get("nodes").get(1).get("top").doubleValue());

        // absolute 逃逸口：保留坐标、不归一化
        ObjectNode absRoot = autoLayout(node("frame_root", "frame", 0, 0, 800, 600), "horizontal");
        ObjectNode absChild = textNode("txt_1", "frame_root", 120, 80, 200, 40, "hi");
        absChild.put("absolute", true);
        StudioAiValidationResult absResult = validator.validate(doc(absRoot, absChild));
        assertTrue(absResult.ok(), absResult.issues().toString());
        assertFalse(absResult.hasNormalization(StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED));
        assertEquals(120.0, absResult.normalizedDocument().get("nodes").get(1).get("left").doubleValue());

        // mode=none 不算生效 autoLayout
        ObjectNode noneRoot = autoLayout(node("frame_root", "frame", 0, 0, 800, 600), "none");
        ObjectNode noneChild = textNode("txt_1", "frame_root", 120, 80, 200, 40, "hi");
        StudioAiValidationResult noneResult = validator.validate(doc(noneRoot, noneChild));
        assertTrue(noneResult.ok(), noneResult.issues().toString());
        assertFalse(noneResult.hasNormalization(StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED));
        assertEquals(120.0, noneResult.normalizedDocument().get("nodes").get(1).get("left").doubleValue());
    }

    @Test
    void qualityBlockersContrastBoundsAndEmptyDocument() {
        StudioAiOutputValidator validator = validator();

        // 对比度阻断（style 显式配色对：#777 on #888 约 1.26:1）
        ObjectNode lowRoot = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode lowText = textNode("txt_1", "frame_root", 16, 16, 200, 40, "hi");
        style(lowText, "color", "#777777");
        style(lowText, "backgroundColor", "#888888");
        StudioAiValidationResult contrast = validator.validate(doc(lowRoot, lowText));
        assertFalse(contrast.ok());
        StudioAiValidationIssue contrastIssue = firstOfCode(contrast, "CONTRAST_BLOCKING");
        assertNotNull(contrastIssue, contrast.issues().toString());
        assertEquals(FailureCategory.QUALITY_BLOCKING, contrastIssue.category());
        assertEquals("$.nodes[1].style.color", contrastIssue.path());

        // 高对比度通过
        ObjectNode okRoot = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode okText = textNode("txt_1", "frame_root", 16, 16, 200, 40, "hi");
        style(okText, "color", "#000000");
        style(okText, "backgroundColor", "#ffffff");
        StudioAiValidationResult okContrast = validator.validate(doc(okRoot, okText));
        assertTrue(okContrast.ok(), okContrast.issues().toString());

        // 对比度（props 显式配色对，合成 Catalog）
        ObjectNode colorForm = childNode("form_1", "demo-form", "root", 10, 10, 200, 100);
        props(colorForm, "title", "ok", "color", "#777", "backgroundColor", "#888");
        StudioAiValidationResult propContrast = syntheticValidator().validate(
                doc(node("root", "demo-root", 0, 0, 400, 400), colorForm));
        assertFalse(propContrast.ok());
        assertHasCode(propContrast, "CONTRAST_BLOCKING");

        // 布局越界：父 100x100，子 right=140 > 100
        ObjectNode smallRoot = node("frame_root", "frame", 0, 0, 100, 100);
        ObjectNode overflow = textNode("txt_1", "frame_root", 90, 10, 50, 20, "hi");
        StudioAiValidationResult bounds = validator.validate(doc(smallRoot, overflow));
        assertFalse(bounds.ok());
        StudioAiValidationIssue boundsIssue = firstOfCode(bounds, "LAYOUT_OUT_OF_BOUNDS");
        assertNotNull(boundsIssue, bounds.issues().toString());
        assertEquals(FailureCategory.LAYOUT_CONFLICT, boundsIssue.category());
        assertEquals("$.nodes[1]", boundsIssue.path());

        // 边界恰好贴边通过
        ObjectNode edgeRoot = node("frame_root", "frame", 0, 0, 100, 100);
        ObjectNode edge = textNode("txt_1", "frame_root", 50, 10, 50, 20, "hi");
        assertTrue(validator.validate(doc(edgeRoot, edge)).ok());

        // hidden / absolute 跳过越界阻断
        ObjectNode hiddenRoot = node("frame_root", "frame", 0, 0, 10, 10);
        ObjectNode hidden = textNode("txt_1", "frame_root", 90, 10, 50, 20, "hi");
        hidden.put("hidden", true);
        assertTrue(validator.validate(doc(hiddenRoot, hidden)).ok());
        ObjectNode absRoot = node("frame_root", "frame", 0, 0, 10, 10);
        ObjectNode absNode = textNode("txt_1", "frame_root", 90, 10, 50, 20, "hi");
        absNode.put("absolute", true);
        assertTrue(validator.validate(doc(absRoot, absNode)).ok());

        // 空文档 / 非对象节点 / 缺 nodes / 非对象根
        assertHasCode(validator.validate(doc()), "EMPTY_DOCUMENT");
        ArrayNode badNodes = MAPPER.createArrayNode().add(1);
        assertHasCode(validator.validate(badNodes), "NODE_NOT_OBJECT");
        ObjectNode missingNodes = MAPPER.createObjectNode();
        assertHasCode(validator.validate(missingNodes), "NODES_REQUIRED");
        ObjectNode nonArrayNodes = MAPPER.createObjectNode();
        nonArrayNodes.putObject("nodes");
        assertHasCode(validator.validate(nonArrayNodes), "NODES_REQUIRED");
        StudioAiValidationResult nullResult = validator.validate(null);
        assertFalse(nullResult.ok());
        assertEquals(FailureCategory.MODEL_OUTPUT_INVALID, nullResult.primaryFailureCategory());
        StudioAiValidationResult scalar = validator.validate(MAPPER.valueToTree("text"));
        assertHasCode(scalar, "INVALID_DOCUMENT");
    }

    @Test
    void documentReferencesAndActionsIntegrity() {
        StudioAiOutputValidator validator = validator();

        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode text = textNode("txt_1", "frame_root", 16, 16, 200, 40, "hi");
        ObjectNode valid = doc(root, text);
        valid.putArray("dataSources").addObject().put("id", "ds_orders");
        valid.putArray("variables").addObject().put("id", "var_kw").put("name", "keyword");
        ArrayNode events = valid.putArray("events");
        ObjectNode event = events.addObject();
        event.put("id", "ev_load");
        event.put("trigger", "pageLoad");
        ArrayNode actions = event.putArray("actions");
        actions.addObject().put("id", "act_1").put("type", "fetchData").put("targetId", "ds_orders");
        ObjectNode setVar = actions.addObject();
        setVar.put("id", "act_2");
        setVar.put("type", "setVariable");
        setVar.putObject("variable").put("id", "var_kw").put("value", "x");
        valid.putArray("actions").addObject().put("id", "act_3").put("type", "setText").put("targetId", "txt_1");
        StudioAiValidationResult validResult = validator.validate(valid);
        assertTrue(validResult.ok(), validResult.issues().toString());

        // 悬空引用
        ObjectNode dangling = doc(root.deepCopy(), text.deepCopy());
        dangling.putArray("dataSources").addObject().put("id", "ds_orders");
        dangling.putArray("variables").addObject().put("id", "var_kw").put("name", "keyword");
        ArrayNode danglingEvents = dangling.putArray("events");
        ArrayNode danglingActions = danglingEvents.addObject().put("id", "ev_1").put("trigger", "pageLoad")
                .putArray("actions");
        danglingActions.addObject().put("type", "fetchData").put("targetId", "ds_missing");
        danglingActions.addObject().put("type", "setVariable")
                .putObject("variable").put("id", "var_missing").put("value", 1);
        dangling.putArray("actions").addObject().put("type", "setText").put("targetId", "node_missing");
        StudioAiValidationResult danglingResult = validator.validate(dangling);
        assertFalse(danglingResult.ok());
        assertHasCode(danglingResult, "DANGLING_DATASOURCE_REF");
        assertHasCode(danglingResult, "DANGLING_VARIABLE_REF");
        assertHasCode(danglingResult, "DANGLING_NODE_REF");
        assertEquals(FailureCategory.REFERENCE_INVALID,
                firstOfCode(danglingResult, "DANGLING_DATASOURCE_REF").category());

        // 条件分支内的动作引用同样校验
        ObjectNode conditional = doc(root.deepCopy(), text.deepCopy());
        conditional.putArray("dataSources").addObject().put("id", "ds_orders");
        ArrayNode condActions = conditional.putArray("events").addObject()
                .put("id", "ev_cond").put("trigger", "click").putArray("actions");
        ObjectNode conditionalAction = condActions.addObject();
        conditionalAction.put("type", "conditional");
        ObjectNode branch = conditionalAction.putArray("conditions").addObject();
        branch.putArray("actions").addObject().put("type", "fetchData").put("targetId", "ds_missing");
        StudioAiValidationResult condResult = validator.validate(conditional);
        assertFalse(condResult.ok());
        StudioAiValidationIssue condIssue = firstOfCode(condResult, "DANGLING_DATASOURCE_REF");
        assertNotNull(condIssue);
        assertTrue(condIssue.path().contains("conditions[0].actions[0].targetId"), condIssue.path());

        // 重复 id / 名称
        ObjectNode dup = doc(root.deepCopy(), text.deepCopy());
        dup.putArray("dataSources").addObject().put("id", "ds_1");
        ((ArrayNode) dup.get("dataSources")).addObject().put("id", "ds_1");
        ArrayNode variables = dup.putArray("variables");
        variables.addObject().put("id", "v1").put("name", "kw").put("scope", "page");
        variables.addObject().put("id", "v1").put("name", "kw").put("scope", "page");
        ArrayNode dupEvents = dup.putArray("events");
        dupEvents.addObject().put("id", "ev_1").putArray("actions");
        dupEvents.addObject().put("id", "ev_1").putArray("actions");
        ArrayNode dupActions = dup.putArray("actions");
        dupActions.addObject().put("id", "a_1").put("type", "toast");
        dupActions.addObject().put("id", "a_1").put("type", "toast");
        StudioAiValidationResult dupResult = validator.validate(dup);
        assertFalse(dupResult.ok());
        assertHasCode(dupResult, "DUPLICATE_DATASOURCE_ID");
        assertHasCode(dupResult, "DUPLICATE_VARIABLE_ID");
        assertHasCode(dupResult, "DUPLICATE_VARIABLE_NAME");
        assertHasCode(dupResult, "DUPLICATE_EVENT_ID");
        assertHasCode(dupResult, "DUPLICATE_ACTION_ID");

        // 动作 url 不安全
        ObjectNode unsafeUrl = doc(root.deepCopy(), text.deepCopy());
        unsafeUrl.putArray("actions").addObject().put("type", "navigate").put("url", "//evil.example");
        StudioAiValidationResult unsafeResult = validator.validate(unsafeUrl);
        assertFalse(unsafeResult.ok());
        assertHasCode(unsafeResult, "UNSAFE_URL");
    }

    @Test
    void validatesAiGeneratedNodeListAndBareNodeArray() {
        StudioAiOutputValidator validator = validator();
        AiGeneratedNode root = new AiGeneratedNode("frame_root", "frame", null, "根容器",
                0, 0, 800, 600, 0, Map.of(), Map.of());
        AiGeneratedNode text = new AiGeneratedNode("txt_1", "text", "frame_root", "文本",
                16, 16, 200, 40, 0, Map.of(), Map.of("text", "你好"));
        StudioAiValidationResult ok = validator.validateNodes(List.of(root, text));
        assertTrue(ok.ok(), ok.issues().toString());

        AiGeneratedNode withUnknownProp = new AiGeneratedNode("txt_1", "text", "frame_root", "文本",
                16, 16, 200, 40, 0, Map.of(), Map.of("text", "你好", "extra", "x"));
        StudioAiValidationResult stripped = validator.validateNodes(List.of(root, withUnknownProp));
        assertTrue(stripped.ok(), stripped.issues().toString());
        assertTrue(stripped.hasNormalization(StudioAiNormalization.PROP_UNKNOWN_STRIPPED));
        assertFalse(stripped.normalizedDocument().get("nodes").get(1).get("props").has("extra"));

        AiGeneratedNode orphan = new AiGeneratedNode("txt_1", "text", "missing_parent", "文本",
                16, 16, 200, 40, 0, Map.of(), Map.of("text", "你好"));
        assertHasCode(validator.validateNodes(List.of(orphan)), "DANGLING_PARENT_ID");

        // 裸节点数组入口
        ArrayNode bare = MAPPER.createArrayNode();
        bare.add(MAPPER.valueToTree(root));
        bare.add(MAPPER.valueToTree(text));
        StudioAiValidationResult bareResult = validator.validate(bare);
        assertTrue(bareResult.ok(), bareResult.issues().toString());
    }

    /** 将辅助构造文档中前两个基础节点名压缩为 4 字符以内，便于单独验证名称长度上限。 */
    private static ObjectNode shortNames(ObjectNode document) {
        ObjectNode root = (ObjectNode) document.get("nodes").get(0);
        root.put("name", "root");
        ObjectNode text = (ObjectNode) document.get("nodes").get(1);
        text.put("name", "text");
        return document;
    }
}
