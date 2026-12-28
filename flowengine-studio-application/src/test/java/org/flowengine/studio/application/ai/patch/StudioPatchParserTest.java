package org.flowengine.studio.application.ai.patch;

import org.flowengine.studio.application.ai.generation.GenerationValidationIssue;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-10 补丁解析单元验收：
 * 七类 op 白名单、整页重写拒绝、字段白名单、安全扫描、baseRevision 声明校验与 markdown 围栏提取。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioPatchParserTest {

    private static final String ALL_OPS_JSON = """
            {"baseRevision":3,"ops":[
              {"op":"add","id":"n_new","type":"text","parentId":"n_root","name":"新文本",
               "left":10,"top":20,"width":120,"height":32,"rotate":0,
               "style":{"color":"#111827","fontSize":16},"props":{"text":"你好"}},
              {"op":"update","id":"n_root","name":"根容器","left":1,"top":2},
              {"op":"remove","id":"n_del"},
              {"op":"move","id":"n_root","left":30,"top":40,"parentId":null},
              {"op":"props","id":"n_root","props":{"text":"改"}},
              {"op":"style","id":"n_root","style":{"fontSize":18}},
              {"op":"layout","id":"n_root","left":5,"top":6,"width":300,"height":200,"rotate":15}
            ]}""";

    @Test
    void parsesAllSevenWhitelistedOpsWithFields() {
        StudioPatchParser.ParseResult result = StudioPatchParser.parse(ALL_OPS_JSON, 3);
        assertTrue(result.ok(), () -> "应解析成功: " + result.issues());
        assertEquals(7, result.ops().size());

        PatchOperation add = result.ops().get(0);
        assertEquals("add", add.op());
        assertEquals("n_new", add.id());
        assertEquals("text", add.type());
        assertEquals("n_root", add.parentId());
        assertEquals(120d, add.width());
        assertEquals(32d, add.height());
        assertTrue(add.hasProps());
        assertEquals("你好", add.props().get("text"));

        PatchOperation update = result.ops().get(1);
        assertEquals("update", update.op());
        assertEquals("根容器", update.name());
        assertEquals(1d, update.left());

        PatchOperation remove = result.ops().get(2);
        assertEquals("remove", remove.op());
        assertEquals("n_del", remove.id());

        PatchOperation move = result.ops().get(3);
        assertEquals("move", move.op());
        assertTrue(move.hasParent());
        assertEquals(null, move.parentId());

        PatchOperation props = result.ops().get(4);
        assertEquals("props", props.op());
        assertEquals("改", props.props().get("text"));

        PatchOperation style = result.ops().get(5);
        assertEquals("style", style.op());
        assertEquals(18, ((Number) style.style().get("fontSize")).intValue());

        PatchOperation layout = result.ops().get(6);
        assertEquals("layout", layout.op());
        assertEquals(300d, layout.width());
        assertEquals(15d, layout.rotate());
    }

    @Test
    void rejectsFullPageRewriteRootFields() {
        for (String forbidden : List.of("nodes", "pages", "components")) {
            String json = "{\"" + forbidden + "\":[{\"id\":\"n_1\",\"type\":\"text\"}]}";
            StudioPatchParser.ParseResult result = StudioPatchParser.parse(json, 3);
            assertFalse(result.ok());
            assertTrue(codes(result).contains("PATCH_REWRITE_REJECTED"),
                    () -> forbidden + " 必须触发 PATCH_REWRITE_REJECTED: " + result.issues());
        }
    }

    @Test
    void rejectsRewriteEvenWhenOpsAlsoPresent() {
        String json = "{\"ops\":[{\"op\":\"remove\",\"id\":\"n_old\"}],\"nodes\":[{\"id\":\"n_x\"}]}";
        StudioPatchParser.ParseResult result = StudioPatchParser.parse(json, 3);
        assertFalse(result.ok());
        assertTrue(codes(result).contains("PATCH_REWRITE_REJECTED"));
    }

    @Test
    void rejectsUnsupportedOpTypeAndUnknownRootField() {
        StudioPatchParser.ParseResult unsupported = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"replace\",\"id\":\"n_root\"}]}", 3);
        assertTrue(codes(unsupported).contains("PATCH_OP_UNSUPPORTED"));

        StudioPatchParser.ParseResult rootField = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"remove\",\"id\":\"n_del\"}],\"extra\":1}", 3);
        assertTrue(codes(rootField).contains("PATCH_INVALID"));
    }

    @Test
    void rejectsDisallowedFieldForOpType() {
        StudioPatchParser.ParseResult styleWithLeft = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"style\",\"id\":\"n_root\",\"style\":{\"color\":\"#111827\"},\"left\":1}]}", 3);
        assertTrue(codes(styleWithLeft).contains("PATCH_INVALID"));

        StudioPatchParser.ParseResult removeWithProps = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"remove\",\"id\":\"n_del\",\"props\":{\"text\":\"x\"}}]}", 3);
        assertTrue(codes(removeWithProps).contains("PATCH_INVALID"));

        StudioPatchParser.ParseResult propsWithStyle = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"props\",\"id\":\"n_root\",\"props\":{\"text\":\"x\"},"
                        + "\"style\":{\"color\":\"#111827\"}}]}", 3);
        assertTrue(codes(propsWithStyle).contains("PATCH_INVALID"));
    }

    @Test
    void rejectsUnsafeScriptEventHandlerAndDangerousUrl() {
        StudioPatchParser.ParseResult script = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"props\",\"id\":\"n_root\",\"props\":{\"text\":\"<script>alert(1)</script>\"}}]}", 3);
        assertTrue(codes(script).contains("UNSAFE_CONTENT"), () -> script.issues().toString());

        StudioPatchParser.ParseResult eventHandler = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"props\",\"id\":\"n_root\",\"props\":{\"onClick\":\"alert(1)\"}}]}", 3);
        assertTrue(codes(eventHandler).contains("UNSAFE_CONTENT"), () -> eventHandler.issues().toString());

        StudioPatchParser.ParseResult javascriptUrl = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"props\",\"id\":\"n_root\",\"props\":{\"link\":\"javascript:alert(1)\"}}]}", 3);
        assertTrue(codes(javascriptUrl).contains("UNSAFE_CONTENT"), () -> javascriptUrl.issues().toString());
    }

    @Test
    void rejectsEmptyOrMalformedOps() {
        assertFalse(StudioPatchParser.parse("", 3).ok());
        assertFalse(StudioPatchParser.parse("not json", 3).ok());
        assertFalse(StudioPatchParser.parse("{\"ops\":[]}", 3).ok());
        assertFalse(StudioPatchParser.parse("{\"ops\":{\"op\":\"remove\"}}", 3).ok());

        StudioPatchParser.ParseResult missingId = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"remove\"}]}", 3);
        assertTrue(codes(missingId).contains("PATCH_INVALID"));

        StudioPatchParser.ParseResult updateNoFields = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"update\",\"id\":\"n_root\"}]}", 3);
        assertTrue(codes(updateNoFields).contains("PATCH_INVALID"));

        StudioPatchParser.ParseResult addNoType = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"add\",\"id\":\"n_new\",\"width\":10,\"height\":10}]}", 3);
        assertTrue(codes(addNoType).contains("PATCH_INVALID"));

        StudioPatchParser.ParseResult badGeometry = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"layout\",\"id\":\"n_root\",\"width\":0}]}", 3);
        assertTrue(codes(badGeometry).contains("PATCH_INVALID"));
    }

    @Test
    void rejectsDeclaredBaseRevisionMismatch() {
        StudioPatchParser.ParseResult mismatch = StudioPatchParser.parse(
                "{\"baseRevision\":2,\"ops\":[{\"op\":\"remove\",\"id\":\"n_del\"}]}", 3);
        assertFalse(mismatch.ok());
        assertTrue(codes(mismatch).contains("REVISION_CONFLICT"));

        StudioPatchParser.ParseResult noExpected = StudioPatchParser.parse(
                "{\"baseRevision\":2,\"ops\":[{\"op\":\"remove\",\"id\":\"n_del\"}]}", null);
        assertTrue(noExpected.ok(), () -> "未传期望 revision 时不校验声明值: " + noExpected.issues());
    }

    @Test
    void extractsJsonFromMarkdownFence() {
        String fenced = "```json\n" + ALL_OPS_JSON + "\n```";
        StudioPatchParser.ParseResult result = StudioPatchParser.parse(fenced, 3);
        assertTrue(result.ok(), () -> "应能提取围栏内 JSON: " + result.issues());
        assertEquals(7, result.ops().size());
    }

    private static List<String> codes(StudioPatchParser.ParseResult result) {
        return result.issues().stream().map(GenerationValidationIssue::code).toList();
    }
}
