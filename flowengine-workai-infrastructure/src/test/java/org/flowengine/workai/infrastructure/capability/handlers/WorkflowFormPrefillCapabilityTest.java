package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * W1 {@code workflow.form.prefill} 单测：纯确定性抽取规则、模板只读评分、
 * 缺失必填、无模板 dataReady=false、非法入参以及租户号下传。不依赖 Spring 容器与数据库。
 */
@Tag("local")
@Tag("dev")
class WorkflowFormPrefillCapabilityTest {

    private static final CapabilityContext CTX =
            new CapabilityContext("000000", 1001L, 7L, false, "127.0.0.1", 1L, 2L, 3L);

    /** 覆写只读查询 seam 的假处理器，避免数据库与 ResultSet mock。 */
    private static final class FakeHandler extends WorkflowFormPrefillCapability {
        private final List<Map<String, Object>> rows;
        private Long seenTenantNum;
        private Integer seenLimit;

        private FakeHandler(List<Map<String, Object>> rows) {
            super(null);
            this.rows = rows;
        }

        @Override
        List<Map<String, Object>> fetchDefinitions(long tenantNum, int limit) {
            this.seenTenantNum = tenantNum;
            this.seenLimit = limit;
            return rows;
        }
    }

    private static Map<String, Object> definition(long id, String formKey, String key, String name, String desc) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("definitionId", "def-" + id);
        row.put("definitionKey", key);
        row.put("name", name);
        row.put("description", desc);
        row.put("formKey", formKey);
        row.put("modelKey", key);
        row.put("categoryId", "cat-" + id);
        row.put("suspensionState", 1);
        row.put("startable", 1);
        return row;
    }

    @Test
    void metadataAndSchemaMatchContract() {
        WorkflowFormPrefillCapability handler = new WorkflowFormPrefillCapability(null);
        assertEquals("workflow.form.prefill", handler.code());
        assertEquals("READ", handler.sideEffect());
        assertFalse(handler.name().isBlank());
        assertFalse(handler.description().isBlank());
        String schema = handler.parametersSchema();
        assertTrue(schema.contains("\"text\""));
        assertTrue(schema.contains("\"formKey\""));
        assertTrue(schema.contains("\"limit\""));
        assertTrue(schema.contains("\"required\":[\"text\"]"));
    }

    // ---------------- 金额抽取与“万”折算 ----------------

    @Test
    void extractAmountNormalizesWanSymbolCommaAndYuan() {
        assertEquals("80000", WorkflowFormPrefillCapability.extractAmount("预算8万").get("value"));
        assertEquals("80000", WorkflowFormPrefillCapability.extractAmount("8万元").get("value"));
        assertEquals("80000", WorkflowFormPrefillCapability.extractAmount("80000元").get("value"));
        assertEquals("1200", WorkflowFormPrefillCapability.extractAmount("¥1,200").get("value"));
        assertEquals("12500.5",
                WorkflowFormPrefillCapability.extractAmount("金额12,500.50元").get("value"));

        Map<String, Object> wan = WorkflowFormPrefillCapability.extractAmount("预算8万");
        assertEquals(0.9d, wan.get("confidence"));
        assertEquals("text", wan.get("source"));
        assertFalse((Boolean) wan.get("needsConfirm"));
        assertNull(WorkflowFormPrefillCapability.extractAmount("本次申请无金额信息"));
    }

    @Test
    void negativeZeroAndOverLimitAmountsAreNotExtractedButNoticed() {
        // 负号必须被识别且不得抽成正数；0/超上限同样不产出 amount 字段
        assertNull(WorkflowFormPrefillCapability.extractAmount("-500元"));
        assertNull(WorkflowFormPrefillCapability.extractAmount("−500元"));
        assertNull(WorkflowFormPrefillCapability.extractAmount("-8万"));
        assertNull(WorkflowFormPrefillCapability.extractAmount("0元"));
        assertNull(WorkflowFormPrefillCapability.extractAmount("9999999999999元"));

        FakeHandler handler = new FakeHandler(List.of());
        Map<String, Object> out = handler.execute(CTX, Map.of("text", "报销-500元"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) out.get("fields");
        assertTrue(fields.stream().noneMatch(f ->
                        "amount".equals(f.get("key")) && !"missing".equals(f.get("source"))),
                "负数金额不得产出有效 amount 字段");

        String notice = String.valueOf(out.get("notice"));
        assertTrue(notice.contains("-500"), "notice 应保留识别原文，实际：" + notice);
        assertTrue(notice.contains("0/负数"), "notice 应说明丢弃原因，实际：" + notice);
        assertTrue(notice.contains("未预填"), "notice 应明确未预填，实际：" + notice);
        assertTrue(notice.contains("人工核对"), "notice 应提示人工核对，实际：" + notice);
    }

    @Test
    void positiveAmountWithLeadingSignStillExtracts() {
        // 回归：合法正数（含千分位/¥）不受负号正则改动影响
        assertEquals("500", WorkflowFormPrefillCapability.extractAmount("500元").get("value"));
        assertEquals("1200", WorkflowFormPrefillCapability.extractAmount("¥1,200").get("value"));
    }

    // ---------------- 数量抽取 ----------------

    @Test
    void extractQuantityWithUnitsAndDoesNotMatchAmount() {
        assertEquals("20台", WorkflowFormPrefillCapability.extractQuantity("采购20台电脑").get("value"));
        assertEquals("3箱", WorkflowFormPrefillCapability.extractQuantity("领3箱A4纸").get("value"));
        assertEquals("2套", WorkflowFormPrefillCapability.extractQuantity("购买2套设备").get("value"));
        assertNull(WorkflowFormPrefillCapability.extractQuantity("金额8万元整"));
    }

    // ---------------- 日期时间抽取 ----------------

    @Test
    void extractAbsoluteAndChineseDateDirectly() {
        Map<String, Object> dt = WorkflowFormPrefillCapability.extractDateTime(
                "要求2026-12-29 10:30前到货", LocalDate.of(2026, 12, 29));
        assertEquals("2026-12-29 10:30", dt.get("value"));
        assertEquals(0.9d, dt.get("confidence"));
        assertEquals("text", dt.get("source"));

        Map<String, Object> cn = WorkflowFormPrefillCapability.extractDateTime(
                "2026年12月29日开会", LocalDate.of(2026, 12, 29));
        assertEquals("2026-12-29", cn.get("value"));
    }

    @Test
    void extractRelativeDateAsRuleInferenceNeedsConfirm() {
        LocalDate today = LocalDate.of(2026, 12, 29);
        Map<String, Object> tomorrow = WorkflowFormPrefillCapability.extractDateTime("明天下午3点前提交", today);
        assertEquals("2026-12-30 15:00", tomorrow.get("value"));
        assertEquals(0.6d, tomorrow.get("confidence"));
        assertEquals("rule", tomorrow.get("source"));
        assertTrue((Boolean) tomorrow.get("needsConfirm"));

        Map<String, Object> dayAfter = WorkflowFormPrefillCapability.extractDateTime("后天休假", today);
        assertEquals("2026-12-31", dayAfter.get("value"));
    }

    // ---------------- 标题/事由/申请人 ----------------

    @Test
    void extractTitleFromIntentPatterns() {
        assertEquals("采购20台电脑",
                WorkflowFormPrefillCapability.extractTitle("我要采购20台电脑，预算8万").get("value"));
        assertEquals("报销差旅费8000元",
                WorkflowFormPrefillCapability.extractTitle("申请报销差旅费8000元").get("value"));
        assertEquals("采购电脑",
                WorkflowFormPrefillCapability.extractTitle("关于采购电脑的申请").get("value"));

        Map<String, Object> fallback = WorkflowFormPrefillCapability.extractTitle("今天天气不错适合外出");
        assertEquals("rule", fallback.get("source"));
        assertTrue((Boolean) fallback.get("needsConfirm"));
    }

    @Test
    void extractReasonAndApplicant() {
        Map<String, Object> reason = WorkflowFormPrefillCapability.extractReason("事由：部门团建需要采购物资");
        assertEquals("部门团建需要采购物资", reason.get("value"));

        assertEquals("张三",
                WorkflowFormPrefillCapability.extractApplicant("申请人：张三").get("value"));
        Map<String, Object> self = WorkflowFormPrefillCapability.extractApplicant("我是李四，申请请假");
        assertEquals("李四", self.get("value"));
        assertEquals("rule", self.get("source"));
    }

    // ---------------- execute 端到端（假模板数据） ----------------

    @Test
    void executeWithMatchedTemplateReturnsAllContractFields() {
        List<Map<String, Object>> rows = List.of(
                definition(1001L, "purchase_form", "purchase_apply", "采购申请", "办公用品、设备采购与物资购置"),
                definition(1002L, "expense_form", "expense_apply", "费用报销申请", "差旅费、发票、费用报销"));
        FakeHandler handler = new FakeHandler(rows);

        Map<String, Object> out = handler.execute(CTX, Map.of(
                "text", "我要采购20台电脑，预算8万元，要求2026-12-30 15:00前到货",
                "limit", 5));

        // 契约顶层字段齐全
        for (String key : List.of("dataReady", "intentText", "recommendedTemplate", "candidates", "fields",
                "missingRequired", "notices", "notice", "sourceRefs")) {
            assertTrue(out.containsKey(key), "缺少契约字段: " + key);
        }
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertEquals("我要采购20台电脑，预算8万元，要求2026-12-30 15:00前到货", out.get("intentText"));

        @SuppressWarnings("unchecked")
        Map<String, Object> recommended = (Map<String, Object>) out.get("recommendedTemplate");
        assertEquals("purchase_form", recommended.get("formKey"));
        assertEquals("采购申请", recommended.get("formName"));
        assertTrue(((Number) recommended.get("confidence")).doubleValue() >= 0.6d);
        assertTrue(String.valueOf(recommended.get("reason")).contains("采购"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> candidates = (List<Map<String, Object>>) out.get("candidates");
        assertFalse(candidates.isEmpty());
        assertEquals(4, candidates.get(0).keySet().size());
        assertTrue(candidates.get(0).keySet().containsAll(Set.of("formKey", "formName", "score", "reason")));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) out.get("fields");
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        for (Map<String, Object> f : fields) {
            assertEquals(Set.of("key", "label", "value", "confidence", "source", "required", "needsConfirm"),
                    f.keySet(), "字段对象必须严格保持契约键集合");
            byKey.put(String.valueOf(f.get("key")), f);
        }
        assertEquals("80000", byKey.get("amount").get("value"));
        assertEquals("20台", byKey.get("quantity").get("value"));
        assertEquals("2026-12-30 15:00", byKey.get("date").get("value"));
        assertEquals("采购20台电脑", byKey.get("title").get("value"));
        assertEquals(0.9d, byKey.get("amount").get("confidence"));
        assertTrue(((List<?>) out.get("missingRequired")).isEmpty());

        // 金额折算留痕 notice（原文保留在通知中，字段对象无额外键）
        assertTrue(String.valueOf(out.get("notice")).contains("8万"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty());
        assertEquals("/workflow/workflow/start", refs.get(0).get("route"));
        assertEquals("route", refs.get(0).get("type"));

        assertEquals(0L, handler.seenTenantNum);
        assertEquals(5, handler.seenLimit);
    }

    @Test
    void executeWithoutTemplateReturnsDataReadyFalseAndNotice() {
        FakeHandler handler = new FakeHandler(List.of());

        Map<String, Object> out = handler.execute(CTX, Map.of("text", "我要报销差旅费8000元"));

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNull(out.get("recommendedTemplate"));
        assertTrue(((List<?>) out.get("candidates")).isEmpty());
        assertTrue(String.valueOf(out.get("notice")).contains("未根据文本匹配"));
        assertFalse(((List<?>) out.get("notices")).isEmpty());
        assertFalse(((List<?>) out.get("sourceRefs")).isEmpty());
        // 即使无模板，确定性抽取字段仍返回
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) out.get("fields");
        assertTrue(fields.stream().anyMatch(f -> "amount".equals(f.get("key"))));
    }

    @Test
    void executeFormKeyMissAndNoKeywordMatchFailsClosed() {
        List<Map<String, Object>> rows = List.of(
                definition(1001L, "purchase_form", "purchase_apply", "采购申请", "办公用品、设备采购"));
        FakeHandler handler = new FakeHandler(rows);

        Map<String, Object> out = handler.execute(CTX,
                Map.of("text", "今天天气不错", "formKey", "not_exist_form"));

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNull(out.get("recommendedTemplate"));
        assertTrue(String.valueOf(out.get("notice")).contains("not_exist_form"));
    }

    @Test
    void executeMissingRequiredFieldsAreMarkedAndListed() {
        List<Map<String, Object>> rows = List.of(
                definition(2001L, "leave_form", "leave_apply", "请假申请", "员工请假、休假、调休、事假病假"));
        FakeHandler handler = new FakeHandler(rows);

        Map<String, Object> out = handler.execute(CTX, Map.of("text", "我要申请请假"));

        @SuppressWarnings("unchecked")
        List<String> missing = (List<String>) out.get("missingRequired");
        assertTrue(missing.contains("date"));
        assertTrue(missing.contains("quantity"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) out.get("fields");
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        for (Map<String, Object> f : fields) {
            byKey.put(String.valueOf(f.get("key")), f);
        }
        Map<String, Object> missingDate = byKey.get("date");
        assertEquals("missing", missingDate.get("source"));
        assertEquals("", missingDate.get("value"));
        assertEquals(0d, missingDate.get("confidence"));
        assertEquals(Boolean.TRUE, missingDate.get("required"));
        assertEquals(Boolean.FALSE, missingDate.get("needsConfirm"));
        // 模板真实命中，dataReady 仍可为 true，但 notice 必须提示缺失必填
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertTrue(String.valueOf(out.get("notice")).contains("必填字段"));
    }

    // ---------------- 非法入参 ----------------

    @Test
    void invalidArgumentsThrowWithContractCode() {
        FakeHandler handler = new FakeHandler(List.of());

        IllegalArgumentException noText = assertThrows(IllegalArgumentException.class,
                () -> handler.execute(CTX, Map.of()));
        assertTrue(noText.getMessage().contains("[WORKFLOW_FORM_PREFILL_INVALID_ARG]"));

        IllegalArgumentException blank = assertThrows(IllegalArgumentException.class,
                () -> handler.execute(CTX, Map.of("text", "   ")));
        assertTrue(blank.getMessage().contains("WORKFLOW_FORM_PREFILL_INVALID_ARG"));

        String tooLong = "x".repeat(4001);
        IllegalArgumentException longText = assertThrows(IllegalArgumentException.class,
                () -> handler.execute(CTX, Map.of("text", tooLong)));
        assertTrue(longText.getMessage().contains("WORKFLOW_FORM_PREFILL_INVALID_ARG"));

        IllegalArgumentException longKey = assertThrows(IllegalArgumentException.class,
                () -> handler.execute(CTX, Map.of("text", "采购", "formKey", "k".repeat(65))));
        assertTrue(longKey.getMessage().contains("WORKFLOW_FORM_PREFILL_INVALID_ARG"));
    }

    @Test
    void tenantNumericIsPassedToReadOnlyQueryAndMissingTenantRejected() {
        FakeHandler handler = new FakeHandler(List.of());
        CapabilityContext badTenant = new CapabilityContext("T-ABC", 1001L, null, false,
                "127.0.0.1", null, null, null);
        handler.execute(badTenant, Map.of("text", "采购"));
        assertEquals(-1L, handler.seenTenantNum);

        CapabilityContext noTenant = new CapabilityContext("  ", 1001L, null, false,
                "127.0.0.1", null, null, null);
        assertThrows(IllegalArgumentException.class,
                () -> handler.execute(noTenant, Map.of("text", "采购")));
    }
}
