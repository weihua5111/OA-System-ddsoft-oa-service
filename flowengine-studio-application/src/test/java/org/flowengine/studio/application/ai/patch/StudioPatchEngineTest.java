package org.flowengine.studio.application.ai.patch;

import org.flowengine.studio.application.ai.generation.GenerationValidationIssue;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-10 元素级补丁引擎单元验收：
 * 按元素 id 局部变更（不整页覆盖）、七类 op 组合、选区作用域、id/目标校验、Catalog 白名单与确定性。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioPatchEngineTest {

    private static final String PAGE = """
            {"nodes":[
              {"id":"n_root","type":"text","name":"根","left":0,"top":0,"width":400,"height":300,"rotate":0,
               "style":{"color":"#111827","fontSize":14},"props":{"text":"根文案"}},
              {"id":"n_child","type":"text","parentId":"n_root","name":"子","left":10,"top":10,"width":100,"height":30,
               "rotate":0,"style":{},"props":{"text":"子文案"}},
              {"id":"n_other","type":"text","name":"其他","left":500,"top":500,"width":100,"height":30,"rotate":0,
               "style":{"color":"#222222"},"props":{"text":"其他文案"}},
              {"id":"n_temp","type":"text","parentId":"n_root","name":"临时","left":20,"top":200,"width":80,"height":20,
               "rotate":0,"style":{},"props":{"text":"待删"}},
              {"id":"n_temp_child","type":"text","parentId":"n_temp","name":"临时子","left":24,"top":204,"width":40,
               "height":16,"rotate":0,"style":{},"props":{"text":"级联删"}}
            ]}""";

    @Test
    void styleOpOnlyTouchesTargetNodeAndFiltersStyleWhitelist() {
        List<PatchOperation> ops = StudioPatchParser.parse("""
                {"ops":[{"op":"style","id":"n_child",
                  "style":{"fontSize":20,"color":"#ff0000","bogusStyleKey":"hack"}}]}""", 3).ops();
        assertEquals(1, ops.size());

        StudioPatchEngine.PatchResult result = StudioPatchEngine.apply(PAGE, ops, "{}", null);
        assertTrue(result.ok(), () -> result.issues().toString());
        assertEquals(5, result.existingNodeCount());
        assertEquals(5, result.nodeCount());
        assertEquals(List.of("n_child"), result.updated());
        assertTrue(result.added().isEmpty());
        assertTrue(result.removed().isEmpty());
        assertTrue(result.deletes().isEmpty());
        assertEquals(List.of("style:n_child"), result.appliedOps());

        // 只产出被修改节点的 upsert，未受影响节点不在 upserts 中（不得整页覆盖）
        List<String> upsertIds = result.upserts().stream().map(node -> String.valueOf(node.get("id"))).toList();
        assertEquals(List.of("n_child"), upsertIds);
        Map<String, Object> updatedNode = result.upserts().get(0);
        @SuppressWarnings("unchecked")
        Map<String, Object> style = (Map<String, Object>) updatedNode.get("style");
        assertEquals(20, ((Number) style.get("fontSize")).intValue());
        assertEquals("#ff0000", style.get("color"));
        assertFalse(style.containsKey("bogusStyleKey"), "白名单外 style 键必须被忽略");
        @SuppressWarnings("unchecked")
        Map<String, Object> props = (Map<String, Object>) updatedNode.get("props");
        assertEquals("子文案", props.get("text"), "style 变更不得改动 props");
        assertEquals(1, result.changes().size());
        assertEquals("n_child", result.changes().get(0).get("nodeId"));
        assertEquals("updated", result.changes().get(0).get("kind"));
        assertEquals(List.of("style"), result.changes().get(0).get("fields"));
        assertEquals(1, result.changedNodes().size());
        assertEquals("n_child", result.changedNodes().get(0).id());
    }

    @Test
    void appliesAllSevenOpsByIdAndReportsScopedChanges() {
        List<PatchOperation> ops = StudioPatchParser.parse("""
                {"ops":[
                  {"op":"add","id":"n_new","type":"text","parentId":"n_root","name":"新增文本",
                   "left":10,"top":10,"width":60,"height":20,"rotate":0,
                   "style":{"color":"#111827"},"props":{"text":"新增"}},
                  {"op":"update","id":"n_root","name":"新根"},
                  {"op":"remove","id":"n_temp"},
                  {"op":"move","id":"n_child","left":12,"top":14},
                  {"op":"props","id":"n_other","props":{"text":"其他改"}},
                  {"op":"style","id":"n_child","style":{"fontSize":22}},
                  {"op":"layout","id":"n_root","width":420,"height":310}
                ]}""", 3).ops();
        assertEquals(7, ops.size());

        StudioPatchEngine.PatchResult result = StudioPatchEngine.apply(PAGE, ops, "{}", null);
        assertTrue(result.ok(), () -> result.issues().toString());
        assertEquals(5, result.existingNodeCount());
        assertEquals(4, result.nodeCount());
        assertEquals(List.of("n_new"), result.added());
        assertEquals(List.of("n_temp", "n_temp_child"), result.removed(), "remove 必须级联删除子孙节点");
        assertEquals(List.of("n_temp", "n_temp_child"), result.deletes());
        assertEquals(List.of("n_root", "n_child", "n_other"), result.updated());
        assertEquals(List.of("add:n_new", "update:n_root", "remove:n_temp", "move:n_child",
                "props:n_other", "style:n_child", "layout:n_root"), result.appliedOps());

        Map<String, Map<String, Object>> byId = result.upserts().stream()
                .collect(Collectors.toMap(n -> String.valueOf(n.get("id")), n -> n));
        assertEquals(4, byId.size(), "upserts 仅含 added + updated 节点");
        assertFalse(byId.containsKey("n_temp"));
        assertFalse(byId.containsKey("n_temp_child"));

        Map<String, Object> addedNode = byId.get("n_new");
        assertEquals("text", addedNode.get("type"));
        assertEquals("n_root", addedNode.get("parentId"));
        assertEquals("新增", asMap(addedNode.get("props")).get("text"));
        assertEquals("#111827", asMap(addedNode.get("style")).get("color"));

        Map<String, Object> root = byId.get("n_root");
        assertEquals("新根", root.get("name"));
        assertEquals(420d, ((Number) root.get("width")).doubleValue());
        assertEquals(310d, ((Number) root.get("height")).doubleValue());

        Map<String, Object> child = byId.get("n_child");
        assertEquals(12d, ((Number) child.get("left")).doubleValue());
        assertEquals(14d, ((Number) child.get("top")).doubleValue());
        assertEquals(22, ((Number) asMap(child.get("style")).get("fontSize")).intValue());

        Map<String, Object> other = byId.get("n_other");
        assertEquals("其他改", asMap(other.get("props")).get("text"));
        assertEquals("#222222", asMap(other.get("style")).get("color"), "props 变更不得改写既有 style");

        assertEquals(6, result.changes().size());
        Map<String, String> changeKinds = result.changes().stream()
                .collect(Collectors.toMap(c -> String.valueOf(c.get("nodeId")),
                        c -> String.valueOf(c.get("kind"))));
        assertEquals("added", changeKinds.get("n_new"));
        assertEquals("updated", changeKinds.get("n_root"));
        assertEquals("updated", changeKinds.get("n_child"));
        assertEquals("updated", changeKinds.get("n_other"));
        assertEquals("removed", changeKinds.get("n_temp"));
    }

    @Test
    void selectionScopeAllowsSelectedAndDescendantsAndRejectsOthers() {
        List<PatchOperation> styleOther = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"style\",\"id\":\"n_other\",\"style\":{\"fontSize\":18}}]}", 3).ops();
        StudioPatchEngine.PatchResult rejected = StudioPatchEngine.apply(PAGE, styleOther, "{}", List.of("n_child"));
        assertFalse(rejected.ok());
        assertTrue(codes(rejected.issues()).contains("PATCH_OUT_OF_SELECTION"), () -> rejected.issues().toString());
        assertTrue(rejected.upserts().isEmpty(), "拒绝时不得产出任何 upsert");

        // 选中父节点时允许修改子孙节点
        List<PatchOperation> styleChild = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"style\",\"id\":\"n_child\",\"style\":{\"fontSize\":18}}]}", 3).ops();
        assertTrue(StudioPatchEngine.apply(PAGE, styleChild, "{}", List.of("n_root")).ok());

        // 仅通过 selectionJson.nodeIds 指定选区
        StudioPatchEngine.PatchResult viaJson = StudioPatchEngine.apply(PAGE, styleOther,
                "{\"nodeIds\":[\"n_other\"]}", null);
        assertTrue(viaJson.ok(), () -> viaJson.issues().toString());

        // bounds 相交选区：n_root/n_child/n_temp 在区域内，n_other(500,500) 区域外
        String bounds = "{\"bounds\":{\"left\":0,\"top\":0,\"width\":50,\"height\":50}}";
        List<PatchOperation> styleOtherByBounds = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"style\",\"id\":\"n_other\",\"style\":{\"fontSize\":18}}]}", 3).ops();
        StudioPatchEngine.PatchResult boundsRejected = StudioPatchEngine.apply(PAGE, styleOtherByBounds, bounds, null);
        assertFalse(boundsRejected.ok());
        assertTrue(codes(boundsRejected.issues()).contains("PATCH_OUT_OF_SELECTION"));
        List<PatchOperation> styleRootByBounds = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"style\",\"id\":\"n_root\",\"style\":{\"fontSize\":18}}]}", 3).ops();
        assertTrue(StudioPatchEngine.apply(PAGE, styleRootByBounds, bounds, null).ok());
    }

    @Test
    void addInsideSelectionMustUseAllowedParent() {
        List<PatchOperation> noParent = StudioPatchParser.parse("""
                {"ops":[{"op":"add","id":"n_new","type":"text","left":1,"top":1,"width":20,"height":10,
                  "props":{"text":"x"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult missingParent = StudioPatchEngine.apply(PAGE, noParent, "{}", List.of("n_child"));
        assertFalse(missingParent.ok());
        assertTrue(codes(missingParent.issues()).contains("PATCH_OUT_OF_SELECTION"));

        List<PatchOperation> outsideParent = StudioPatchParser.parse("""
                {"ops":[{"op":"add","id":"n_new","type":"text","parentId":"n_root","left":1,"top":1,
                  "width":20,"height":10,"props":{"text":"x"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult parentRejected = StudioPatchEngine.apply(PAGE, outsideParent, "{}",
                List.of("n_child"));
        assertFalse(parentRejected.ok());
        assertTrue(codes(parentRejected.issues()).contains("PATCH_OUT_OF_SELECTION"));

        List<PatchOperation> allowedParent = StudioPatchParser.parse("""
                {"ops":[{"op":"add","id":"n_new","type":"text","parentId":"n_child","left":1,"top":1,
                  "width":20,"height":10,"props":{"text":"x"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult ok = StudioPatchEngine.apply(PAGE, allowedParent, "{}", List.of("n_child"));
        assertTrue(ok.ok(), () -> ok.issues().toString());
        assertEquals(List.of("n_new"), ok.added());
    }

    @Test
    void rejectsMissingTargetParentAndIdConflict() {
        List<PatchOperation> missingTarget = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"update\",\"id\":\"n_missing\",\"name\":\"x\"}]}", 3).ops();
        StudioPatchEngine.PatchResult targetResult = StudioPatchEngine.apply(PAGE, missingTarget, "{}", null);
        assertFalse(targetResult.ok());
        assertTrue(codes(targetResult.issues()).contains("PATCH_TARGET_NOT_FOUND"));

        List<PatchOperation> conflict = StudioPatchParser.parse("""
                {"ops":[{"op":"add","id":"n_root","type":"text","left":1,"top":1,"width":20,"height":10,
                  "props":{"text":"x"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult conflictResult = StudioPatchEngine.apply(PAGE, conflict, "{}", null);
        assertFalse(conflictResult.ok());
        assertTrue(codes(conflictResult.issues()).contains("PATCH_ID_CONFLICT"));

        List<PatchOperation> missingParent = StudioPatchParser.parse("""
                {"ops":[{"op":"add","id":"n_new","type":"text","parentId":"n_ghost","left":1,"top":1,
                  "width":20,"height":10,"props":{"text":"x"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult missingParentResult = StudioPatchEngine.apply(PAGE, missingParent, "{}", null);
        assertFalse(missingParentResult.ok());
        assertTrue(codes(missingParentResult.issues()).contains("PATCH_TARGET_NOT_FOUND"));
    }

    @Test
    void catalogWhitelistFiltersPropsAndRejectsUnknownType() {
        List<PatchOperation> propsOps = StudioPatchParser.parse("""
                {"ops":[{"op":"props","id":"n_child","props":{"text":"新文案","bogusField":"hack"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult propsResult = StudioPatchEngine.apply(PAGE, propsOps, "{}", null);
        assertTrue(propsResult.ok(), () -> propsResult.issues().toString());
        Map<String, Object> props = asMap(propsResult.upserts().get(0).get("props"));
        assertEquals("新文案", props.get("text"));
        assertFalse(props.containsKey("bogusField"), "未登记 props 键必须被丢弃");
        assertEquals("text", propsResult.upserts().get(0).get("type"));

        List<PatchOperation> badType = StudioPatchParser.parse("""
                {"ops":[{"op":"add","id":"n_bad","type":"not_a_real_type","left":1,"top":1,"width":20,
                  "height":10,"props":{"text":"x"}}]}""", 3).ops();
        StudioPatchEngine.PatchResult typeResult = StudioPatchEngine.apply(PAGE, badType, "{}", null);
        assertFalse(typeResult.ok());
        assertTrue(codes(typeResult.issues()).contains("CATALOG_INVALID"), () -> typeResult.issues().toString());
    }

    @Test
    void rejectsEmptyOpsAndInvalidPageContent() {
        StudioPatchEngine.PatchResult empty = StudioPatchEngine.apply(PAGE, List.of(), "{}", null);
        assertFalse(empty.ok());
        assertTrue(codes(empty.issues()).contains("PATCH_INVALID"));

        List<PatchOperation> ops = StudioPatchParser.parse(
                "{\"ops\":[{\"op\":\"remove\",\"id\":\"n_temp\"}]}", 3).ops();
        StudioPatchEngine.PatchResult badPage = StudioPatchEngine.apply("not-json", ops, "{}", null);
        assertFalse(badPage.ok());
        assertTrue(codes(badPage.issues()).contains("PATCH_INVALID"));
    }

    @Test
    void outputIsDeterministicForSameInput() {
        List<PatchOperation> ops = StudioPatchParser.parse("""
                {"ops":[
                  {"op":"style","id":"n_child","style":{"fontSize":19}},
                  {"op":"props","id":"n_other","props":{"text":"改"}},
                  {"op":"add","id":"n_new","type":"text","left":1,"top":2,"width":30,"height":12,
                   "props":{"text":"新增"}}
                ]}""", 3).ops();
        StudioPatchEngine.PatchResult first = StudioPatchEngine.apply(PAGE, ops, "{}", null);
        StudioPatchEngine.PatchResult second = StudioPatchEngine.apply(PAGE, ops, "{}", null);
        assertTrue(first.ok());
        assertEquals(second.ok(), first.ok());
        assertEquals(second.upserts(), first.upserts());
        assertEquals(second.changes(), first.changes());
        assertEquals(second.appliedOps(), first.appliedOps());
        assertEquals(second.added(), first.added());
        assertEquals(second.updated(), first.updated());
        assertEquals(second.removed(), first.removed());
        assertNotEquals(0, first.upserts().size());
    }

    private static List<String> codes(List<GenerationValidationIssue> issues) {
        return issues.stream().map(GenerationValidationIssue::code).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        assertTrue(value instanceof Map<?, ?>, "期望 Map，实际: " + value);
        return (Map<String, Object>) value;
    }
}
