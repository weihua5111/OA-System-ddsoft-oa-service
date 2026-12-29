package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * {@link WorkflowPrecheckCapability} 只读装配测试：用匿名 {@link NamedParameterJdbcTemplate}
 * 按 SQL 片段返回构造行（仓库既有测试风格，不引入 Mockito），覆盖缺金额 dataReady=false、
 * 阈值结论、拆分/重复历史装配、异常租户跳过历史与输出契约字段。
 */
@Tag("local")
@Tag("dev")
class WorkflowPrecheckCapabilityTest {

    private final List<Map<String, Object>> splitRows = new ArrayList<>();
    private final List<Map<String, Object>> duplicateRows = new ArrayList<>();

    private NamedParameterJdbcTemplate jdbc() {
        return new NamedParameterJdbcTemplate(new DriverManagerDataSource()) {
            @Override
            public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
                // T-02/T-04：formKey 归一先查真实定义表 fe_wf_proc_info（按入参 key 直接命中）
                if (sql.contains("FROM fe_wf_proc_info")) {
                    Object key = paramSource.getValue("k");
                    return List.of(Map.of("key", key == null ? "" : String.valueOf(key)));
                }
                // 重复申请历史：真实表 fe_wf_inst_info 按标题精确匹配
                if (sql.contains("name = :title")) {
                    return duplicateRows;
                }
                // 拆分历史：真实表 fe_wf_inst_info 按归一后的 proc_key 过滤
                if (sql.contains("FROM fe_wf_inst_info") && sql.contains("proc_key = :definitionKey")) {
                    return splitRows;
                }
                return List.of();
            }
        };
    }

    private CapabilityContext ctx(String tenant, Long uid) {
        return new CapabilityContext(tenant, uid, null, false, "test", null, null, null);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> findCheck(Map<String, Object> out, String code) {
        for (Object o : (List<Object>) out.get("checks")) {
            Map<String, Object> c = (Map<String, Object>) o;
            if (code.equals(c.get("code"))) {
                return c;
            }
        }
        throw new AssertionError("缺少检查项 " + code);
    }

    @Test
    void missingAmountReturnsDataReadyFalseWithNoticeAndSourceRefs() {
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());
        Map<String, Object> out = cap.execute(ctx("000000", 1001L), Map.of());

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNotNull(out.get("notice"));
        assertFalse(String.valueOf(out.get("notice")).isBlank());
        assertTrue(out.get("sourceRefs") instanceof List<?> list && !list.isEmpty());
        assertEquals("UNAVAILABLE", findCheck(out, "amount.valid").get("result"));
        // 契约输出字段齐全
        for (String key : List.of("verdict", "riskScore", "riskLevel", "checks", "summary", "sourceRefs")) {
            assertTrue(out.containsKey(key), "缺少输出字段 " + key);
        }
    }

    @Test
    void missingAmountWithAllChecksUnavailableReturnsIncompleteUnknown() {
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());
        Map<String, Object> out = cap.execute(ctx("000000", 1001L), Map.of());

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals("INCOMPLETE", out.get("verdict"));
        assertEquals("UNKNOWN", out.get("riskLevel"));
        assertEquals(0, out.get("riskScore"));
        assertTrue(String.valueOf(out.get("summary")).contains("预审未完成"));
        assertTrue(String.valueOf(out.get("summary")).contains("不得作为通过依据"));
        // 既有 dataReady=false notice 仍保留
        assertNotNull(out.get("notice"));
        assertFalse(String.valueOf(out.get("notice")).isBlank());
    }

    @Test
    void amountInCountersignBandReturnsWarnAndHonestUnavailableNotice() {
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("amount", 100000);
        args.put("title", "采购电脑");
        args.put("formKey", "proc_purchase");

        Map<String, Object> out = cap.execute(ctx("000000", 1001L), args);

        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertEquals("WARN", out.get("verdict"));
        assertEquals(20, out.get("riskScore"));
        // 单条 WARN=20 分，按 <25 LOW 口径为 LOW（WARN 结论与风险等级是两个维度）
        assertEquals("LOW", out.get("riskLevel"));
        assertEquals("WARN", findCheck(out, "amount.threshold").get("result"));
        // 无预算/黑名单数据源时必须如实 UNAVAILABLE 并在 notice 列出
        assertEquals("UNAVAILABLE", findCheck(out, "budget.limit").get("result"));
        assertEquals("UNAVAILABLE", findCheck(out, "supplier.blacklist").get("result"));
        String notice = String.valueOf(out.get("notice"));
        assertTrue(notice.contains("budget.limit") && notice.contains("supplier.blacklist"));
        assertTrue(out.get("sourceRefs") instanceof List<?> list && list.size() >= 2);
    }

    @Test
    void splitHistoryRowsDriveSplitWarn() {
        splitRows.add(row("INST-S1", "采购", 60000d, "RUNNING"));
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());

        Map<String, Object> args = new LinkedHashMap<>();
        args.put("amount", 3000);
        args.put("title", "采购办公用品");
        args.put("formKey", "proc_office");
        Map<String, Object> out = cap.execute(ctx("000000", 1001L), args);

        assertEquals("WARN", findCheck(out, "split.suspicion").get("result"));
        assertEquals("WARN", out.get("verdict"));
    }

    @Test
    void duplicateHistoryRowsDriveDuplicateWarn() {
        duplicateRows.add(row("INST-D1", "采购电脑", 10000d, "RUNNING"));
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());

        Map<String, Object> args = new LinkedHashMap<>();
        args.put("amount", 10000);
        args.put("title", "采购电脑");
        args.put("formKey", "proc_purchase");
        Map<String, Object> out = cap.execute(ctx("000000", 1001L), args);

        assertEquals("WARN", findCheck(out, "duplicate.recent").get("result"));
    }

    @Test
    void invalidTenantSkipsHistoryAndMarksUnavailableWithoutThrowing() {
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("amount", 1000);
        args.put("title", "采购");
        args.put("formKey", "proc_x");

        Map<String, Object> out = cap.execute(ctx("T-ABC", 1001L), args);
        // T-04：租户非法时 formKey 无法归一，禁止假 PASS：dataReady=false / INCOMPLETE + 中文 notice
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals("INCOMPLETE", out.get("verdict"));
        assertTrue(String.valueOf(out.get("notice")).contains("formKey"));
        assertEquals("UNAVAILABLE", findCheck(out, "split.suspicion").get("result"));
        assertEquals("UNAVAILABLE", findCheck(out, "duplicate.recent").get("result"));
    }

    @Test
    void unresolvedFormKeyReturnsIncompleteWithChineseNoticeWithoutFakePass() {
        // T-04：formKey 是表单 key（fd_2），所有定义源均无法映射时不得 0 行假 PASS
        NamedParameterJdbcTemplate emptyJdbc = new NamedParameterJdbcTemplate(new DriverManagerDataSource()) {
            @Override
            public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
                return List.of();
            }
        };
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(emptyJdbc);
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("amount", 1000);
        args.put("title", "采购办公用品");
        args.put("formKey", "fd_2");

        Map<String, Object> out = cap.execute(ctx("000000", 1001L), args);

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals("INCOMPLETE", out.get("verdict"));
        assertEquals("UNKNOWN", out.get("riskLevel"));
        String notice = String.valueOf(out.get("notice"));
        assertTrue(notice.contains("fd_2"), "notice 应回显未解析的 formKey");
        assertTrue(notice.contains("definition_key"), "notice 应说明表单 key 与定义 key 口径差异");
        assertEquals("UNAVAILABLE", findCheck(out, "split.suspicion").get("result"));
    }

    @Test
    void tolerantAmountParsingFromFormData() {
        WorkflowPrecheckCapability cap = new WorkflowPrecheckCapability(jdbc());
        Map<String, Object> formData = new LinkedHashMap<>();
        formData.put("amount", "¥12,000.00");
        formData.put("budgetLimit", "50000");
        Map<String, Object> args = Map.of("formData", formData);

        Map<String, Object> out = cap.execute(ctx("000000", 1001L), args);
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertEquals("WARN", findCheck(out, "amount.threshold").get("result"));
        assertEquals("PASS", findCheck(out, "budget.limit").get("result"));
    }

    private static Map<String, Object> row(String id, String name, Double amount, String status) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("instance_id", id);
        r.put("name", name);
        r.put("status", status);
        r.put("variables", amount == null ? null : "{\"amount\":" + amount + "}");
        r.put("start_time", null);
        return r;
    }
}
