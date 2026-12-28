package org.flowengine.web.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.service.impl.ImAiReplyRecommendService;
import org.flowengine.system.service.impl.ImAiWorkspaceService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * IM AI 工作台 Spec 一致性单测（IM-AI-NATIVE-4.0）：
 * 1) 21 条 Action Manifest 的风险/确认/事件/object_type/幂等/Schema 与冻结契约一致；
 * 2) spec/evals/im-ai-workspace/cases.json 每条用例 must_call 的动作已注册且被扩展支持。
 * 仓库根从 user.dir 向上查找（存在 spec/evals 即停），兼容 surefire 以模块目录为工作目录。
 */
@Tag("dev")
@Tag("local")
class ImAiWorkspaceSpecConsistencyTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** action -> [object_type, capability_type, risk, requires_confirmation, events...] */
    private static final Map<String, String[]> CONTRACT = new LinkedHashMap<>();

    static {
        // QUERY L0
        CONTRACT.put("im.unread.aggregate", new String[]{"D2ImMessage", "QUERY", "L0", "false"});
        CONTRACT.put("im.todo.list", new String[]{"ImAiTodo", "QUERY", "L0", "false"});
        CONTRACT.put("im.digest.generate", new String[]{"D2ImMessage", "QUERY", "L0", "false"});
        CONTRACT.put("im.digest.sub.get", new String[]{"ImAiDigestSub", "QUERY", "L0", "false"});
        CONTRACT.put("im.digest.history", new String[]{"ImAiDigest", "QUERY", "L0", "false"});
        CONTRACT.put("im.takeover.rule.list", new String[]{"ImAiTakeoverRule", "QUERY", "L0", "false"});
        CONTRACT.put("im.ai.audit.list", new String[]{"ImAiAuditLog", "QUERY", "L0", "false"});
        CONTRACT.put("im.faq.list", new String[]{"ImAiFaq", "QUERY", "L0", "false"});
        CONTRACT.put("im.reply.recommend", new String[]{"D2ImMessage", "QUERY", "L0", "false"});
        // DRAFT L1
        CONTRACT.put("im.faq.draft", new String[]{"ImAiFaq", "DRAFT", "L1", "false"});
        // COMMAND L1
        CONTRACT.put("im.faq.hit", new String[]{"ImAiFaq", "COMMAND", "L1", "false", "ImAiFaqChanged"});
        CONTRACT.put("im.digest.check", new String[]{"ImAiDigest", "COMMAND", "L1", "false", "ImAiDigestChanged"});
        // COMMAND L2
        CONTRACT.put("im.todo.persist", new String[]{"ImAiTodo", "COMMAND", "L2", "true", "ImAiTodoChanged"});
        CONTRACT.put("im.todo.complete", new String[]{"ImAiTodo", "COMMAND", "L2", "true", "ImAiTodoChanged"});
        CONTRACT.put("im.todo.remove", new String[]{"ImAiTodo", "COMMAND", "L2", "true", "ImAiTodoChanged"});
        CONTRACT.put("im.todo.schedule", new String[]{"ImAiTodo", "COMMAND", "L2", "true", "ImAiTodoChanged"});
        CONTRACT.put("im.digest.sub.save", new String[]{"ImAiDigestSub", "COMMAND", "L2", "true", "ImAiDigestSubChanged"});
        CONTRACT.put("im.takeover.rule.save", new String[]{"ImAiTakeoverRule", "COMMAND", "L2", "true", "ImAiTakeoverRuleChanged"});
        CONTRACT.put("im.takeover.rule.delete", new String[]{"ImAiTakeoverRule", "COMMAND", "L2", "true", "ImAiTakeoverRuleChanged"});
        CONTRACT.put("im.faq.save", new String[]{"ImAiFaq", "COMMAND", "L2", "true", "ImAiFaqChanged"});
        CONTRACT.put("im.faq.delete", new String[]{"ImAiFaq", "COMMAND", "L2", "true", "ImAiFaqChanged"});
    }

    private static final class Provider<T> implements ObjectProvider<T> {
        private final T target;
        Provider(T target) { this.target = target; }
        @Override public T getIfAvailable() { return target; }
    }

    private static Path repoRoot() {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("spec/evals")) && Files.isDirectory(dir.resolve("spec/actions"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("无法从 user.dir 向上定位仓库根（需存在 spec/evals 与 spec/actions）");
    }

    @Test
    void manifestsShouldMatchFrozenContract() throws Exception {
        Path root = repoRoot();
        assertEquals(21, CONTRACT.size());
        for (Map.Entry<String, String[]> entry : CONTRACT.entrySet()) {
            String action = entry.getKey();
            String[] expected = entry.getValue();
            Path manifestPath = root.resolve("spec/actions").resolve(action + ".json");
            assertTrue(Files.isRegularFile(manifestPath), "缺少 Action Manifest: " + manifestPath);
            JsonNode manifest = MAPPER.readTree(Files.readString(manifestPath));

            assertEquals(action, manifest.path("action").asText(), "action 名不一致: " + action);
            assertEquals("1.0.0", manifest.path("version").asText(), action + " version 应为 1.0.0");
            assertEquals(expected[0], manifest.path("object_type").asText(), action + " object_type 不一致");
            assertEquals(expected[1], manifest.path("capability_type").asText(), action + " capability_type 不一致");
            assertEquals(expected[2], manifest.path("risk").asText(), action + " risk 不一致");
            assertEquals(Boolean.parseBoolean(expected[3]), manifest.path("requires_confirmation").asBoolean(),
                    action + " requires_confirmation 不一致");
            assertTrue(manifest.has("requires_confirmation"), action + " 缺少 requires_confirmation");
            assertFalse(manifest.path("requires_human_approval").asBoolean(true),
                    action + " requires_human_approval 应为 false");

            // events 必须与契约一致
            List<String> expectedEvents = new ArrayList<>();
            for (int i = 4; i < expected.length; i++) {
                expectedEvents.add(expected[i]);
            }
            List<String> actualEvents = new ArrayList<>();
            JsonNode events = manifest.path("events");
            assertTrue(events.isArray(), action + " events 应为数组");
            for (JsonNode e : events) {
                actualEvents.add(e.asText());
            }
            assertEquals(expectedEvents, actualEvents, action + " events 不一致");

            // 统一规则
            List<String> perms = new ArrayList<>();
            manifest.path("permissions").forEach(p -> perms.add(p.asText()));
            assertTrue(perms.contains("portal:layout:query"), action + " permissions 缺少 portal:layout:query");
            assertEquals("request_key", manifest.path("idempotency").path("strategy").asText(),
                    action + " idempotency.strategy 应为 request_key");
            assertEquals(86400, manifest.path("idempotency").path("ttl_seconds").asInt(),
                    action + " idempotency.ttl_seconds 应为 86400");
            assertEquals(500, manifest.path("slo").path("p95_ms").asInt(), action + " slo.p95_ms 应为 500");
            assertEquals(1500, manifest.path("slo").path("p99_ms").asInt(), action + " slo.p99_ms 应为 1500");
            assertEquals("99.99%", manifest.path("slo").path("availability").asText(),
                    action + " slo.availability 应为 99.99%");
            assertTrue(manifest.path("audit").path("required").asBoolean(false), action + " audit.required 应为 true");
            assertTrue(manifest.path("agent_allowed").asBoolean(false), action + " agent_allowed 应为 true");

            // dry_run 规则：QUERY/DRAFT=false，COMMAND=true
            boolean expectDryRun = "COMMAND".equals(expected[1]);
            assertTrue(manifest.has("dry_run"), action + " 缺少 dry_run");
            assertEquals(expectDryRun, manifest.path("dry_run").asBoolean(), action + " dry_run 不一致");
            assertFalse(manifest.path("effects").isEmpty() || manifest.path("effects").isMissingNode(),
                    action + " effects 必填");
            assertTrue(manifest.path("preconditions").size() >= 1, action + " preconditions 必填");
            assertFalse(manifest.path("audience").isMissingNode() || manifest.path("audience").isEmpty(),
                    action + " audience 必填");
            assertFalse(manifest.path("data_scope").asText("").isBlank(), action + " data_scope 必填");
            assertFalse(manifest.path("business_definition").asText("").isBlank(),
                    action + " business_definition 必填");
            assertEquals("spec/schema/action/" + action + ".input.json", manifest.path("input_schema").asText(),
                    action + " input_schema 路径不一致");
            assertEquals("spec/schema/action/" + action + ".output.json", manifest.path("output_schema").asText(),
                    action + " output_schema 路径不一致");
            assertTrue(Files.isRegularFile(root.resolve(manifest.path("input_schema").asText())),
                    action + " 输入 Schema 文件缺失");
            assertTrue(Files.isRegularFile(root.resolve(manifest.path("output_schema").asText())),
                    action + " 输出 Schema 文件缺失");
        }
    }

    @Test
    void evalCasesMustCallRegisteredAndSupportedActions() throws Exception {
        Path root = repoRoot();
        Path casesPath = root.resolve("spec/evals/im-ai-workspace/cases.json");
        assertTrue(Files.isRegularFile(casesPath), "缺少评测用例集: " + casesPath);
        JsonNode document = MAPPER.readTree(Files.readString(casesPath));
        JsonNode cases = document.isArray() ? document : document.path("cases");
        assertTrue(cases.isArray() && !cases.isEmpty(), "评测用例 cases 必须为非空数组");

        ImAiWorkspaceActionExtension extension = new ImAiWorkspaceActionExtension(
                new Provider<ImAiWorkspaceService>(null), new Provider<ImAiReplyRecommendService>(null));

        int checked = 0;
        for (JsonNode c : cases) {
            String caseId = c.path("id").asText("");
            JsonNode expected = c.path("expected");
            JsonNode mustCall = expected.has("must_call") ? expected.path("must_call") : expected.path("mustCall");
            if (!mustCall.isArray() || mustCall.isEmpty()) {
                continue;
            }
            Iterator<JsonNode> it = mustCall.elements();
            while (it.hasNext()) {
                String action = it.next().asText();
                checked++;
                assertTrue(Files.isRegularFile(root.resolve("spec/actions").resolve(action + ".json")),
                        "用例 " + caseId + " must_call 动作未注册: " + action);
                assertTrue(extension.supports(action),
                        "用例 " + caseId + " must_call 动作未被 ImAiWorkspaceActionExtension 支持: " + action);
            }
        }
        assertTrue(checked > 0, "用例集未包含任何 must_call 校验项");
    }
}
