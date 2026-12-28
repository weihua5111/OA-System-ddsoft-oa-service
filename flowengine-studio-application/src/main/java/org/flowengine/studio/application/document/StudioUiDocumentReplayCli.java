package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * STUDIO-AI-03-WP2：现有页面只读回放 Java 入口（由 scripts/ai-native/replay_studio_pages_v2.py 调用）。
 * <p>
 * 输入：JSON 文件 {pages:[{pageId,delFlag,revision,content}]}（content 为 studio_page.content 原串，由
 * Python psycopg2 只读 SELECT 提供，本入口不访问数据库）。
 * 输出：JSON 文件，逐页给出解析/升级结果、校验问题（按同源 Schema）、v1 兼容再序列化与往返比较。
 * 用法：java ... StudioUiDocumentReplayCli &lt;input.json&gt; &lt;output.json&gt; [catalogPolicy]
 * 20261227-chenweihua
 */
public final class StudioUiDocumentReplayCli {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private StudioUiDocumentReplayCli() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("用法: StudioUiDocumentReplayCli <input.json> <output.json> [catalogPolicy]");
            System.exit(2);
        }
        Path inputPath = Paths.get(args[0]).toAbsolutePath().normalize();
        Path outputPath = Paths.get(args[1]).toAbsolutePath().normalize();
        String catalogPolicy = args.length >= 3 && args[2] != null && !args[2].isBlank()
                ? args[2].trim() : UiDocumentValidateOptions.CATALOG_POLICY_TOLERANT;

        JsonNode inputRoot = MAPPER.readTree(Files.readAllBytes(inputPath));
        JsonNode pagesNode = inputRoot != null && inputRoot.isObject()
                ? inputRoot.get("pages") : inputRoot;
        if (pagesNode == null || !pagesNode.isArray()) {
            throw new IllegalArgumentException("回放输入缺少 pages 数组: " + inputPath);
        }

        UiDocumentValidateOptions options = UiDocumentValidateOptions.defaults().catalogPolicy(catalogPolicy);
        Path schemaPath = UiDocumentSchemaLoader.resolveDefaultPath();
        JsonNode schema = UiDocumentSchemaLoader.loadCached(schemaPath);
        String schemaTitle = schema.has("title") && schema.get("title").isTextual()
                ? schema.get("title").textValue() : null;
        String catalogPath;
        try {
            catalogPath = StudioCatalogLoader.resolveDefaultPath().toString();
        } catch (RuntimeException e) {
            catalogPath = null;
        }

        ObjectNode result = MAPPER.createObjectNode();
        result.put("generatedAt", OffsetDateTime.now().toString());
        result.put("schemaPath", schemaPath.toString());
        result.put("schemaTitle", schemaTitle);
        result.put("catalogPolicy", catalogPolicy);
        if (catalogPath == null) {
            result.putNull("catalogPath");
        } else {
            result.put("catalogPath", catalogPath);
        }
        ArrayNode pagesResult = MAPPER.createArrayNode();
        int okCount = 0;
        for (int i = 0; i < pagesNode.size(); i++) {
            JsonNode pageNode = pagesNode.get(i);
            ObjectNode pageResult = replayPage(pageNode, options);
            if (pageResult.get("ok").asBoolean(false)) {
                okCount++;
            }
            pagesResult.add(pageResult);
        }
        result.put("pageCount", pagesResult.size());
        result.put("okCount", okCount);
        result.set("pages", pagesResult);

        Files.writeString(outputPath, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(result),
                StandardCharsets.UTF_8);
        System.out.println("[wp2-replay-java] pages=" + pagesResult.size() + " ok=" + okCount
                + " schema=" + schemaPath);
    }

    private static ObjectNode replayPage(JsonNode pageNode, UiDocumentValidateOptions options) {
        ObjectNode out = MAPPER.createObjectNode();
        String pageId = pageNode != null && pageNode.hasNonNull("pageId")
                ? pageNode.get("pageId").asText() : null;
        String delFlag = pageNode != null && pageNode.has("delFlag") && !pageNode.get("delFlag").isNull()
                ? pageNode.get("delFlag").asText() : null;
        int revision = pageNode != null && pageNode.has("revision") && pageNode.get("revision").isIntegralNumber()
                ? pageNode.get("revision").intValue() : 0;
        out.put("pageId", pageId);
        if (delFlag == null) {
            out.putNull("delFlag");
        } else {
            out.put("delFlag", delFlag);
        }
        out.put("revision", revision);

        String content = null;
        boolean contentPresent = false;
        if (pageNode != null && pageNode.has("content") && !pageNode.get("content").isNull()) {
            JsonNode contentNode = pageNode.get("content");
            if (contentNode.isTextual()) {
                content = contentNode.textValue();
            } else {
                content = contentNode.toString();
            }
            contentPresent = true;
        }

        JsonNode parsedRaw = null;
        String sourceKind = inspectSourceKind(content, contentPresent);
        if ("v1".equals(sourceKind) || "v2".equals(sourceKind) || "unsupported_version".equals(sourceKind)) {
            try {
                parsedRaw = MAPPER.readTree(content);
            } catch (RuntimeException | IOException e) {
                parsedRaw = null;
            }
        }
        out.put("sourceKind", sourceKind);

        try {
            UiDocumentReadResult result = UiDocumentMapper.readDocument(content, options);
            out.put("ok", result.ok());
            if (result.upgradedFrom() == null) {
                out.putNull("upgradedFrom");
            } else {
                out.put("upgradedFrom", result.upgradedFrom());
            }
            ArrayNode issues = (ArrayNode) MAPPER.valueToTree(result.issues());
            out.set("issues", issues);
            out.put("errorCount", result.errors().size());
            out.put("warningCount", result.warnings().size());
            if (result.ok()) {
                JsonNode doc = result.document();
                out.put("nodeCount", countNodes(doc == null ? null : doc.get("nodes")));
                ObjectNode roundTrip = MAPPER.createObjectNode();
                ObjectNode v1Compat = UiDocumentMapper.decompile(doc, false);
                String v1CompatJson = UiDocumentMapper.serializeV1Compat(doc, false);
                String v2Json = UiDocumentMapper.serializeV2(doc);
                roundTrip.put("v1CompatBytes", v1CompatJson.getBytes(StandardCharsets.UTF_8).length);
                roundTrip.put("v2Bytes", v2Json.getBytes(StandardCharsets.UTF_8).length);
                UiDocumentReadResult reUpgraded = UiDocumentMapper.upgradeDocumentV1(v1Compat, options);
                boolean v2ToV1ToV2Equal = reUpgraded.ok()
                        && UiDocumentJson.jsonEquals(reUpgraded.document(), doc);
                roundTrip.put("v2ToV1ToV2Equal", v2ToV1ToV2Equal);
                boolean decompileMatchesOriginal = parsedRaw != null
                        && parsedRaw.isObject()
                        && UiDocumentJson.jsonEquals(v1Compat, parsedRaw);
                roundTrip.put("decompileMatchesOriginal", decompileMatchesOriginal);
                // v2 原生 JSON 再读取（验证 serialize v2 可被同一读取链路接受）
                UiDocumentReadResult v2ReRead = UiDocumentMapper.readDocument(v2Json, options);
                boolean v2ReReadEqual = v2ReRead.ok() && "v2".equals(v2ReRead.upgradedFrom())
                        && UiDocumentJson.jsonEquals(v2ReRead.document(), doc);
                roundTrip.put("v2SerializeReReadEqual", v2ReReadEqual);
                out.set("roundTrip", roundTrip);
            }
        } catch (RuntimeException e) {
            UiDocumentIssue issue = UiDocumentIssue.error("REPLAY_EXCEPTION", "$",
                    "回放处理异常: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            out.put("ok", false);
            out.putNull("upgradedFrom");
            out.set("issues", MAPPER.valueToTree(new UiDocumentIssue[]{issue}));
            out.put("errorCount", 1);
            out.put("warningCount", 0);
            out.put("processingError", e.getClass().getName() + ": " + e.getMessage());
        }
        return out;
    }

    private static String inspectSourceKind(String content, boolean contentPresent) {
        if (!contentPresent || content == null) {
            return "missing_content";
        }
        String trimmed = content.trim();
        if (trimmed.isEmpty()) {
            return "empty_content";
        }
        JsonNode parsed;
        try {
            parsed = MAPPER.readTree(trimmed);
        } catch (IOException e) {
            return "invalid_json";
        }
        if (parsed == null || !parsed.isObject()) {
            return "non_object";
        }
        if (parsed.has("version")) {
            JsonNode version = parsed.get("version");
            if (version.isTextual() && UiDocumentMapper.VERSION.equals(version.textValue())) {
                return "v2";
            }
            // STUDIO-AI-03-R1：历史数字 version=1 与无 version 同为 v1 形态
            if (version.isNumber() && version.doubleValue() == 1.0d) {
                return "v1";
            }
            return "unsupported_version";
        }
        return "v1";
    }

    private static int countNodes(JsonNode nodes) {
        if (nodes == null || !nodes.isArray()) {
            return 0;
        }
        List<JsonNode> stack = new ArrayList<>();
        nodes.forEach(stack::add);
        int count = 0;
        while (!stack.isEmpty()) {
            JsonNode node = stack.remove(stack.size() - 1);
            if (node == null || !node.isObject()) {
                continue;
            }
            count++;
            JsonNode children = node.get("children");
            if (children != null && children.isArray()) {
                children.forEach(stack::add);
            }
        }
        return count;
    }
}
