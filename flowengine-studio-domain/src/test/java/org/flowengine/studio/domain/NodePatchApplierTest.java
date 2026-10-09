package org.flowengine.studio.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NodePatchApplier 差分合并单测（方案 (b)）。
 *
 * 守五件最容易写错的事：
 *   ① 新增节点追加进 nodes；
 *   ② 字段变更的节点按 id 替换（不重排，未变更节点原样保留）；
 *   ③ 被删节点按 id 移除，其余不受影响；
 *   ④ 非 nodes 顶层字段（comments/view/background）原样保留；
 *   ⑤ 坏数据拒绝：content 非对象 / upserts 缺 id 都抛 IllegalArgumentException。
 *
 * 20261006-chenweihua
 *
 * 20261009-chenweihua：补@Tag("local")。
 * 本仓库 surefire 用 `<groups>${profiles.active}</groups>` 做分组过滤，匹配不到任何 @Tag
 * 就默认跑 0 个用例 —— 之前这个类没有 @Tag，`mvn test` 与 `-Plocal test` 都是
 * 「Tests run: 0、BUILD SUCCESS」，看着绿其实一次都没跑过（本轮改签名后才发现）。
 * 加了 @Tag 后 `mvn -o -Plocal -pl flowengine-studio-domain test` 才真正执行。
 */
@Tag("local")
class NodePatchApplierTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static String content(String nodesJson) {
        return "{\"nodes\":" + nodesJson + ",\"comments\":[],\"view\":{\"width\":1200,\"height\":800},\"background\":\"#fff\"}";
    }

    /**
     * 轻量负载：仅含 id 与几何，够测合入即可。
     *
     * 20261009-chenweihua：返回 JSON 字符串而非 JsonNode —— apply 的入参已从
     * Jackson 节点改成字符串（跨 Jackson 大版本，见 NodePatchApplier 类注释）。
     * 断言侧仍用 Jackson 2 读回结果，那部分是纯校验，不受影响。
     */
    private static String node(String id, int left) {
        return MAPPER.createObjectNode()
                .put("id", id)
                .put("type", "rect")
                .put("left", left)
                .put("top", 0)
                .put("width", 100)
                .put("height", 80)
                .put("rotate", 0)
                .toString();
    }

    @Test
    void addsNewNode() throws Exception {
        String newNode = node("b", 300);
        String out = NodePatchApplier.apply(
                content("[{\"id\":\"a\",\"left\":0},{\"id\":\"c\",\"left\":200}]"),
                List.of(newNode),
                Set.of());
        JsonNode root = MAPPER.readTree(out);
        assertEquals(3, root.get("nodes").size());
        // 追加在末尾：原 [a,c] + b ⇒ [a,c,b]。20261006-chenweihua
        assertEquals("b", root.get("nodes").get(2).get("id").asText());
        assertEquals(300, root.get("nodes").get(2).get("left").asInt());
    }

    @Test
    void replacesChangedNodeById() throws Exception {
        String changed = node("a", 999);
        String out = NodePatchApplier.apply(
                content("[{\"id\":\"a\",\"left\":0},{\"id\":\"c\",\"left\":200}]"),
                List.of(changed),
                Set.of());
        JsonNode root = MAPPER.readTree(out);
        assertEquals(2, root.get("nodes").size());
        assertEquals("a", root.get("nodes").get(0).get("id").asText());
        assertEquals(999, root.get("nodes").get(0).get("left").asInt());
        assertEquals("c", root.get("nodes").get(1).get("id").asText());
        assertEquals(200, root.get("nodes").get(1).get("left").asInt());
    }

    @Test
    void removesDeletedNodeById() throws Exception {
        String out = NodePatchApplier.apply(
                content("[{\"id\":\"a\",\"left\":0},{\"id\":\"b\",\"left\":10},{\"id\":\"c\",\"left\":200}]"),
                List.of(),
                Set.of("b"));
        JsonNode root = MAPPER.readTree(out);
        assertEquals(2, root.get("nodes").size());
        assertEquals("a", root.get("nodes").get(0).get("id").asText());
        assertEquals("c", root.get("nodes").get(1).get("id").asText());
    }

    @Test
    void preservesNonNodeTopFields() throws Exception {
        String out = NodePatchApplier.apply(
                content("[{\"id\":\"a\",\"left\":0}]"),
                List.of(node("b", 5)),
                Set.of());
        JsonNode root = MAPPER.readTree(out);
        assertEquals("#fff", root.get("background").asText());
        assertTrue(root.get("comments").isArray());
        assertEquals(1200, root.get("view").get("width").asInt());
    }

    @Test
    void rejectsNonObjectContent() {
        assertThrows(IllegalArgumentException.class,
                () -> NodePatchApplier.apply("not-json{", List.of(), Set.of()));
        assertThrows(IllegalArgumentException.class,
                () -> NodePatchApplier.apply("\"just-a-string\"", List.of(), Set.of()));
    }

    @Test
    void rejectsUpsertWithoutId() {
        String noId = MAPPER.createObjectNode().put("left", 1).toString();
        assertThrows(IllegalArgumentException.class,
                () -> NodePatchApplier.apply(content("[{\"id\":\"a\"}]"), List.of(noId), Set.of()));
    }

    @Test
    void badNodesArrayTreatedAsEmpty() throws Exception {
        // nodes 非数组 → 按空数组处理，upserts 直接追加，不抛异常
        String out = NodePatchApplier.apply(
                "{\"nodes\":\"bad\",\"comments\":[]}",
                List.of(node("a", 7)),
                Set.of());
        JsonNode root = MAPPER.readTree(out);
        assertEquals(1, root.get("nodes").size());
        assertEquals("a", root.get("nodes").get(0).get("id").asText());
    }

    @Test
    void nullDeletesTreatedAsEmpty() throws Exception {
        String out = NodePatchApplier.apply(
                content("[{\"id\":\"a\",\"left\":0}]"),
                List.of(),
                null);
        JsonNode root = MAPPER.readTree(out);
        assertEquals(1, root.get("nodes").size());
        assertEquals("a", root.get("nodes").get(0).get("id").asText());
    }

    @Test
    void viewOverridesTopLevelWhenPresent() throws Exception {
        String src = "{\"nodes\":[{\"id\":\"a\"}],\"view\":{\"x\":1,\"y\":2,\"zoom\":1}}";
        String out = NodePatchApplier.apply(
                src,
                List.of(),
                Set.of(),
                "{\"x\":10,\"y\":20,\"zoom\":3}");
        JsonNode root = MAPPER.readTree(out);
        assertEquals(10, root.get("view").get("x").asInt());
        assertEquals(3, root.get("view").get("zoom").asInt());
    }

    @Test
    void nullViewKeepsTopLevelView() throws Exception {
        String src = "{\"nodes\":[{\"id\":\"a\"}],\"view\":{\"x\":1,\"y\":2,\"zoom\":1}}";
        String out = NodePatchApplier.apply(src, List.of(), Set.of(), null);
        JsonNode root = MAPPER.readTree(out);
        assertEquals(1, root.get("view").get("x").asInt());
    }

    @Test
    void rejectsNonObjectView() {
        assertThrows(
                IllegalArgumentException.class,
                () -> NodePatchApplier.apply(
                        content("[{\"id\":\"a\"}]"),
                        List.of(),
                        Set.of(),
                        "[1,2]"));
    }
}
