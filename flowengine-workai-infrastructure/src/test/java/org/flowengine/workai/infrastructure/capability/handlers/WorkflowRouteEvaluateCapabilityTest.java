package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * W3 {@code workflow.route.evaluate} 处理器单测（无真实 DB）：
 * 策略表缺失容错降级、无记录默认策略、自定义策略生效、输出契约字段与来源引用。
 */
@Tag("dev")
@Tag("local")
class WorkflowRouteEvaluateCapabilityTest {

    private NamedParameterJdbcTemplate jdbc;
    private WorkflowRouteEvaluateCapability handler;

    private static CapabilityContext ctx() {
        return new CapabilityContext("000000", 7L, null, false, "test", null, null, null);
    }

    @BeforeEach
    void setUp() {
        jdbc = mock(NamedParameterJdbcTemplate.class);
        handler = new WorkflowRouteEvaluateCapability(jdbc);
    }

    @Test
    void metadataMatchesContract() {
        assertEquals("workflow.route.evaluate", handler.code());
        assertEquals("READ", handler.sideEffect());
    }

    @Test
    void missingPolicyTableFallsBackToDefaultWithoutThrowing() {
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class)))
                .thenThrow(new DataAccessResourceFailureException(
                        "relation \"fe_wf_auto_approve_policy\" does not exist"));

        Map<String, Object> out = handler.execute(ctx(), Map.of("amount", 100));

        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertEquals(WorkflowRiskRoutingEngine.POLICY_VERSION, out.get("policyVersion"));
        assertEquals("LOW", out.get("riskLevel"));
        assertTrue(Boolean.TRUE.equals(out.get("autoApproveEligible")));
        String notice = String.valueOf(out.get("notice"));
        assertTrue(notice.contains("不可用"), notice);
        assertTrue(notice.contains(WorkflowRiskRoutingEngine.POLICY_VERSION));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertEquals(2, refs.size());
        assertTrue(refs.toString().contains(WorkflowRouteEvaluateCapability.CLASSIC_TASK_ROUTE));
        assertNotNull(out.get("breakdown"));
        assertNotNull(out.get("path"));
        assertNotNull(out.get("blockReasonDetails"));
    }

    @Test
    void noPolicyRowUsesDefaultAndNotice() {
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenReturn(List.of());

        Map<String, Object> out = handler.execute(ctx(), Map.of("amount", 100, "riskScore", 10));

        assertEquals(WorkflowRiskRoutingEngine.POLICY_VERSION, out.get("policyVersion"));
        assertTrue(String.valueOf(out.get("notice")).contains("默认策略"));
        assertEquals("LOW", out.get("riskLevel"));
        assertTrue(Boolean.TRUE.equals(out.get("autoApproveEligible")));
    }

    @Test
    void customPolicyRowOverridesThresholdAndVersion() {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("form_key", "*");
        row.put("enabled", Boolean.TRUE);
        row.put("amount_threshold", 5000d);
        row.put("sampling_rate", 0.2d);
        row.put("rollback_window_hours", 12);
        row.put("policy_version", "smart-route-test");
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenReturn(List.of(row));

        // 4000 元：默认阈值 3000 会拦截，自定义阈值 5000 下放行
        Map<String, Object> out = handler.execute(ctx(), Map.of("amount", 4000));

        assertEquals("smart-route-test", out.get("policyVersion"));
        assertEquals("LOW", out.get("riskLevel"));
        assertTrue(Boolean.TRUE.equals(out.get("autoApproveEligible")),
                String.valueOf(out.get("autoApproveBlockReasons")));
    }

    @Test
    void missingAmountAddsBlockReasonAndNotice() {
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenReturn(List.of());

        Map<String, Object> out = handler.execute(ctx(), Map.of("riskScore", 0));

        assertFalse(Boolean.TRUE.equals(out.get("autoApproveEligible")));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("autoApproveBlockReasons");
        assertTrue(reasons.contains("AMOUNT_MISSING"));
        assertTrue(String.valueOf(out.get("notice")).contains("AMOUNT_MISSING"));
    }

    @Test
    void crossOrgProducesHighPathAndBlockReason() {
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenReturn(List.of());

        Map<String, Object> out = handler.execute(ctx(),
                Map.of("amount", 100, "crossOrg", true, "urgent", true));

        assertFalse(Boolean.TRUE.equals(out.get("autoApproveEligible")));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("autoApproveBlockReasons");
        assertTrue(reasons.contains("CROSS_ORG"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> path = (List<Map<String, Object>>) out.get("path");
        assertEquals(3, path.size());
        // 紧急 SLA 减半：部门负责人基础 24h → 12h
        assertEquals(12d, path.get(0).get("slaHours"));
        assertTrue(String.valueOf(path.get(0).get("ruleRef")).contains("urgent"));
    }
}
