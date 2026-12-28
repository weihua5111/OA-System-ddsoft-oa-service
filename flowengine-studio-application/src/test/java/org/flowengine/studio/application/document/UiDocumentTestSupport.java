package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * STUDIO-AI-03-WP2 单测共享数据与工具。
 * 基线样本与 WP1 uiDocument.spec.ts 的 BASELINE_V1 逐字同源。
 * 20261227-chenweihua
 */
final class UiDocumentTestSupport {

    static final String BASELINE_V1_JSON = """
            {
              "nodes": [
                {
                  "id": "n_g2hsj3k65", "type": "shapeRect", "left": 244, "top": 314,
                  "width": 140, "height": 100, "rotate": 0, "name": "矩形",
                  "zIndex": 1, "locked": false, "hidden": false, "groupId": null, "parentId": null,
                  "style": {
                    "fill": { "type": "solid", "color": "#dbeafe", "opacity": 1 },
                    "stroke": { "color": "#2563eb", "width": 2 }
                  },
                  "radius": 0, "opacity": 1, "props": {},
                  "transformOriginX": 1, "transformOriginY": 1
                },
                {
                  "id": "n_g2hsj3k69", "type": "shapeRect", "left": 168, "top": 218,
                  "width": 140, "height": 100, "rotate": 0, "name": "矩形",
                  "zIndex": 2, "locked": false, "hidden": false, "groupId": null, "parentId": null,
                  "style": {
                    "fill": { "type": "solid", "color": "#fde68a", "opacity": 1 },
                    "stroke": { "color": "#2563eb", "width": 2 }
                  },
                  "radius": 0, "opacity": 1, "props": {}
                },
                {
                  "id": "tx_g2hsj3k6b", "type": "text", "left": 61, "top": 233,
                  "width": 200, "height": 32, "rotate": 0, "name": "文本",
                  "zIndex": 3, "locked": false, "hidden": false, "groupId": null, "parentId": null,
                  "style": { "color": "#111827", "fontSize": 16, "textAlign": "center", "vAlign": "middle" },
                  "radius": 0, "opacity": 1, "props": { "text": "文字内容" }
                }
              ],
              "comments": [],
              "view": { "x": 0, "y": 0, "zoom": 1 },
              "background": null,
              "guides": []
            }
            """;

    private UiDocumentTestSupport() {
    }

    static JsonNode parse(String json) {
        try {
            return UiDocumentJson.MAPPER.readTree(json);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static com.fasterxml.jackson.databind.node.ObjectNode baselineV1() {
        return (com.fasterxml.jackson.databind.node.ObjectNode) parse(BASELINE_V1_JSON);
    }

    static UiDocumentValidateOptions catalogOff() {
        return UiDocumentValidateOptions.defaults().catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_OFF);
    }

    static com.fasterxml.jackson.databind.node.ObjectNode baseV2() {
        UiDocumentReadResult result = UiDocumentMapper.compile(baselineV1(), catalogOff());
        if (!result.ok()) {
            throw new IllegalStateException("基线升级失败: " + result.errors());
        }
        return (com.fasterxml.jackson.databind.node.ObjectNode) result.document();
    }

    @SuppressWarnings("unchecked")
    static <T extends JsonNode> T clone(T node) {
        return (T) node.deepCopy();
    }

    static Path moduleDir() {
        return Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
    }

    /** 从 user.dir 向上找仓库根（以 spec/studio/ui-document-v2.schema.json 为锚点）。 */
    static Path repoRoot() {
        Path cursor = moduleDir();
        while (cursor != null) {
            if (Files.isRegularFile(cursor.resolve("spec/studio/ui-document-v2.schema.json"))) {
                return cursor;
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("无法从 " + moduleDir() + " 向上定位仓库根");
    }

    static JsonNode fixture() {
        Path file = repoRoot().resolve("spec/studio/ui-document-v2.samples/document-samples.json");
        try {
            if (!Files.isRegularFile(file)) {
                throw new IllegalStateException("共享样本文件不存在: " + file);
            }
            return UiDocumentJson.MAPPER.readTree(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new IllegalStateException("读取共享样本失败: " + file, e);
        }
    }

    static String issueKey(UiDocumentIssue issue) {
        return issue.code() + "|" + issue.path() + "|" + issue.severity() + "|"
                + (issue.keyword() == null ? "" : issue.keyword());
    }

    static List<String> actualIssueKeys(List<UiDocumentIssue> issues) {
        List<String> keys = new ArrayList<>();
        for (UiDocumentIssue issue : issues) {
            keys.add(issueKey(issue));
        }
        Collections.sort(keys);
        return keys;
    }

    static List<String> expectedIssueKeys(JsonNode expectIssues) {
        List<String> keys = new ArrayList<>();
        if (expectIssues != null && expectIssues.isArray()) {
            for (JsonNode node : expectIssues) {
                String code = text(node, "code");
                String path = text(node, "path");
                String severity = text(node, "severity");
                String keyword = text(node, "keyword");
                keys.add(code + "|" + path + "|" + severity + "|" + (keyword == null ? "" : keyword));
            }
        }
        Collections.sort(keys);
        return keys;
    }

    static String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
