package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP2：提示词版本化（哈希校验 / 加载 / 渲染 / 可追溯 / JSON 约束注入）单测。 */
@Tag("local")
class PromptVersionRegistryTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void loadsRepositoryPromptTemplatesAndVerifiesHashes() {
        PromptVersionRegistry registry = new PromptVersionRegistry(new ContextProperties());
        assertEquals("v1", registry.version());
        assertEquals(4, registry.size());
        List<PromptVersionRegistry.PromptVersion> all = registry.all();
        assertEquals(all.stream().map(PromptVersionRegistry.PromptVersion::id).sorted().toList(),
                all.stream().map(PromptVersionRegistry.PromptVersion::id).toList(), "模板应按 id 升序");
        for (String id : List.of("studio.generation.system", "studio.generation.user",
                "studio.generation.repair", "studio.generation.json-constraint")) {
            PromptVersionRegistry.PromptVersion prompt = registry.require(id);
            assertEquals("v1", prompt.version());
            assertEquals(64, prompt.sha256().length());
            assertEquals(ContextText.sha256Hex(prompt.template()), prompt.sha256(), "sha256 必须可复算: " + id);
            assertEquals(8, prompt.shortSha().length());
            assertEquals(id + "@v1#" + prompt.sha256().substring(0, 8), prompt.tag());
            assertFalse(prompt.description().isBlank());
        }
        assertEquals(64, registry.fingerprint().length());
        assertEquals(registry.fingerprint(), new PromptVersionRegistry(new ContextProperties()).fingerprint(),
                "同一模板集合指纹必须确定");
        assertTrue(registry.revisionTag().startsWith("v1@"));
        assertEquals(12, registry.revisionTag().length() - 3);
    }

    @Test
    void rendersPlaceholdersDeterministically() {
        PromptVersionRegistry registry = new PromptVersionRegistry(new ContextProperties());
        String rendered = registry.render("studio.generation.json-constraint", Map.of("maxNodes", "12"));
        assertTrue(rendered.contains("不超过 12"));
        assertFalse(rendered.contains("{{maxNodes}}"));
        assertTrue(rendered.contains("{\"nodes\":[...]}"));
        assertTrue(rendered.contains("禁止 markdown"));
        assertTrue(rendered.contains("修复轮"));
        String system = registry.render("studio.generation.system", Map.of(
                "catalogIndex", "IDX", "catalogDetail", "DET", "designSystem", "DS",
                "pageSummary", "PAGE", "blockSummary", "BLK", "maxNodes", "80", "jsonConstraint", "JSONC"));
        assertTrue(system.contains("IDX") && system.contains("JSONC"));
        assertFalse(system.contains("{{catalogIndex}}"));
        String missing = registry.render("studio.generation.user", Map.of("intent", "CREATE_PAGE"));
        assertTrue(missing.contains("CREATE_PAGE"));
        assertTrue(missing.contains("{{prompt}}"), "未提供的占位符保持原样便于发现缺参");
        assertThrows(IllegalStateException.class, () -> registry.require("no.such.template"));
        assertTrue(registry.find("no.such.template").isEmpty());
    }

    @Test
    void jsonConstraintInjectionAppendsSchemaAndFallbackNote() {
        PromptVersionRegistry registry = new PromptVersionRegistry(new ContextProperties());
        JsonOutputConstraintAssembler assembler = new JsonOutputConstraintAssembler(registry);
        JsonOutputConstraintAssembler.ConstraintInjection injection = assembler.inject("你是生成器。", 60);
        assertEquals("studio.generation.json-constraint", injection.templateId());
        assertEquals("v1", injection.version());
        PromptVersionRegistry.PromptVersion prompt = registry.require(JsonOutputConstraintAssembler.JSON_CONSTRAINT_PROMPT_ID);
        assertEquals(prompt.shortSha(), injection.shaPrefix());
        assertTrue(injection.prompt().startsWith("你是生成器。"));
        assertTrue(injection.prompt().contains("输出 JSON 约束"));
        assertTrue(injection.prompt().contains("不超过 60"));
        assertTrue(injection.prompt().contains("禁止 markdown 代码围栏"));
        assertTrue(injection.prompt().contains("修复轮"));
        assertTrue(injection.fallbackNote().contains("INVALID_JSON"));
        assertTrue(injection.fallbackNote().contains("不静默丢弃"));
        assertNotNull(assembler.constraintText(JsonOutputConstraintAssembler.DEFAULT_MAX_NODES));
        JsonOutputConstraintAssembler.ConstraintInjection emptyBase = assembler.inject("  ");
        assertTrue(emptyBase.prompt().startsWith("输出 JSON 约束"));
    }

    @Test
    void failsFastOnTamperedHashDuplicateIdVersionMismatchAndMissingFields(@TempDir Path tempDir) throws Exception {
        Path v1 = Files.createDirectories(tempDir.resolve("v1"));

        Path tampered = v1.resolve("a.json");
        Files.writeString(tampered, templateJson("t.a", "v1", "hello", "deadbeef"), StandardCharsets.UTF_8);
        IllegalStateException hashError = assertThrows(IllegalStateException.class,
                () -> new PromptVersionRegistry(tempDir, "v1"));
        assertTrue(hashError.getMessage().contains("sha256"), hashError.getMessage());
        Files.delete(tampered);

        String okSha = ContextText.sha256Hex("hello");
        Files.writeString(v1.resolve("a.json"), templateJson("t.a", "v2", "hello", okSha), StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, () -> new PromptVersionRegistry(tempDir, "v1"));
        Files.delete(v1.resolve("a.json"));

        Files.writeString(v1.resolve("a.json"), templateJson("t.a", "v1", "hello", okSha), StandardCharsets.UTF_8);
        Files.writeString(v1.resolve("b.json"), templateJson("t.a", "v1", "hello", okSha), StandardCharsets.UTF_8);
        IllegalStateException duplicate = assertThrows(IllegalStateException.class,
                () -> new PromptVersionRegistry(tempDir, "v1"));
        assertTrue(duplicate.getMessage().contains("重复"), duplicate.getMessage());
        Files.delete(v1.resolve("b.json"));

        Files.writeString(v1.resolve("b.json"), "{\"id\":\"t.b\",\"version\":\"v1\"}", StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, () -> new PromptVersionRegistry(tempDir, "v1"));
        Files.delete(v1.resolve("b.json"));

        PromptVersionRegistry ok = new PromptVersionRegistry(tempDir, "v1");
        assertEquals(1, ok.size());
        assertEquals("t.a@v1#" + okSha.substring(0, 8), ok.require("t.a").tag());
        assertThrows(IllegalStateException.class, () -> new PromptVersionRegistry(tempDir, "v2"));
        assertThrows(IllegalStateException.class, () -> new PromptVersionRegistry(tempDir.resolve("missing"), "v1"));
    }

    @Test
    void resolvesDirectoryFromExplicitPropertyEnvRelativeAndAbsolute(@TempDir Path tempDir) throws Exception {
        // 从仓库根向上查找：以 user.dir（模块目录）向上能找到仓库根 spec/prompts/studio-generation
        Path resolved = PromptVersionRegistry.resolveDirectory(null, null,
                PromptVersionRegistry.DEFAULT_PROMPTS_DIR, Path.of("").toAbsolutePath());
        assertTrue(Files.isDirectory(resolved.resolve("v1")), "应解析到含 v1 的提示词目录: " + resolved);
        Path repoRoot = resolved.toAbsolutePath().normalize();

        Path nested = Files.createDirectories(tempDir.resolve("a/b/c"));
        Path specDir = Files.createDirectories(tempDir.resolve("spec/prompts/studio-generation/v1"));
        Files.writeString(specDir.resolve("x.json"),
                templateJson("t.x", "v1", "body", ContextText.sha256Hex("body")), StandardCharsets.UTF_8);
        Path found = PromptVersionRegistry.resolveDirectory(null, null,
                PromptVersionRegistry.DEFAULT_PROMPTS_DIR, nested);
        assertEquals(tempDir.resolve("spec/prompts/studio-generation").toAbsolutePath().normalize(),
                found.toAbsolutePath().normalize());
        Path absolute = PromptVersionRegistry.resolveDirectory(repoRoot.toString(), null,
                "ignored", Path.of("").toAbsolutePath());
        assertEquals(repoRoot, absolute.toAbsolutePath().normalize());
        assertThrows(IllegalStateException.class, () -> PromptVersionRegistry.resolveDirectory(
                tempDir.resolve("nope").toString(), null, "ignored", nested));
    }

    @Test
    void classpathBundledTemplatesMatchRepositorySpecAndServeAsStartupFallback() {
        // 20261227-chenweihua 集成：随包内置模板必须与仓库 spec 模板一致（防漂移），且在文件系统找不到目录时兜底
        PromptVersionRegistry repositoryRegistry = new PromptVersionRegistry(new ContextProperties());
        Map<String, PromptVersionRegistry.PromptVersion> bundled = PromptVersionRegistry.loadFromClasspath("v1");
        assertNotNull(bundled, "classpath 应包含随包内置的 v1 提示词模板");
        assertEquals(4, bundled.size());
        assertEquals(repositoryRegistry.all().stream().map(p -> p.id() + "@" + p.sha256()).toList(),
                bundled.values().stream().map(p -> p.id() + "@" + p.sha256()).toList(),
                "resources 内模板必须与 spec/prompts 模板逐 id 与 sha256 一致");

        ContextProperties missingDir = new ContextProperties();
        missingDir.setPromptsDir("no-such-prompts-dir-for-fallback-check");
        PromptVersionRegistry fallback = new PromptVersionRegistry(missingDir);
        assertEquals(4, fallback.size(), "文件系统找不到提示词目录时应回退随包模板而不是阻断启动");
        assertEquals(repositoryRegistry.fingerprint(), fallback.fingerprint());
    }

    private static String templateJson(String id, String version, String template, String sha) throws Exception {
        return "{\"id\":" + MAPPER.writeValueAsString(id)
                + ",\"version\":" + MAPPER.writeValueAsString(version)
                + ",\"description\":\"test\""
                + ",\"template\":" + MAPPER.writeValueAsString(template)
                + ",\"sha256\":" + MAPPER.writeValueAsString(sha) + "}";
    }
}
