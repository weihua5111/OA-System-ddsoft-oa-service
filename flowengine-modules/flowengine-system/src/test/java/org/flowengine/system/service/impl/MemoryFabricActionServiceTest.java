package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysMemoryAudit;
import org.flowengine.system.domain.SysMemoryEntry;
import org.flowengine.system.mapper.SysMemoryAuditMapper;
import org.flowengine.system.mapper.SysMemoryEntryMapper;
import org.flowengine.system.service.KnowledgeActionPort;
import org.flowengine.system.service.OntologyRegistryActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-10 记忆织体：类型校验、冲突取代、TTL、软删审计、检索命中追踪与上下文预算。 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class MemoryFabricActionServiceTest {
    @Mock SysMemoryEntryMapper entryMapper;
    @Mock SysMemoryAuditMapper auditMapper;
    @Mock ObjectProvider<OntologyRegistryActionPort> ontologyProvider;
    @Mock ObjectProvider<KnowledgeActionPort> knowledgeProvider;
    @Mock OntologyRegistryActionPort ontology;
    @Mock KnowledgeActionPort knowledge;

    private MemoryFabricActionService service() {
        when(ontologyProvider.getIfAvailable()).thenReturn(ontology);
        when(knowledgeProvider.getIfAvailable()).thenReturn(knowledge);
        return new MemoryFabricActionService(entryMapper, auditMapper, ontologyProvider, knowledgeProvider);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void writeShouldRejectUnknownTypeAndSupersedeConflictingKey() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            assertTrue(assertThrows(ServiceException.class, () -> service().write(Map.of(
                "memoryType", "UNKNOWN", "content", "x"))).getMessage().contains("MEMORY_TYPE_INVALID"));
            SysMemoryEntry prev = new SysMemoryEntry();
            prev.setMemoryId(5L); prev.setVersion(1); prev.setStatus("ACTIVE"); prev.setContent("旧值");
            when(entryMapper.selectList(any())).thenReturn(List.of(prev));
            Map<String, Object> out = service().write(Map.of("memoryType", "WORK", "subjectId", "u1",
                "memoryKey", "k1", "content", "新值", "ttlSeconds", 60));
            assertEquals("CONFLICT_SUPERSEDED", out.get("conflict"));
            assertEquals(2, out.get("version"));
            assertEquals("SUPERSEDED", prev.getStatus());
            assertTrue(out.get("expiresAt") != null);
            verify(entryMapper).updateById(prev);
            verify(auditMapper, times(2)).insert(any(org.flowengine.system.domain.SysMemoryAudit.class));
        }
    }

    @Test
    void deleteShouldSoftDeleteAndAudit() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysMemoryEntry row = new SysMemoryEntry();
            row.setMemoryId(6L); row.setStatus("ACTIVE");
            when(entryMapper.selectOne(any())).thenReturn(row);
            Map<String, Object> out = service().delete(6L);
            assertEquals("DELETED", out.get("status"));
            assertEquals("DELETED", row.getStatus());
            verify(auditMapper).insert(any(org.flowengine.system.domain.SysMemoryAudit.class));
        }
    }

    @Test
    void contextGraphShouldClampBudgetAndMarkTruncation() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysMemoryEntry a = new SysMemoryEntry(); a.setMemoryId(1L); a.setContent("a".repeat(400)); a.setStatus("ACTIVE"); a.setUpdatedAt(LocalDateTime.now());
            SysMemoryEntry b = new SysMemoryEntry(); b.setMemoryId(2L); b.setContent("b".repeat(400)); b.setStatus("ACTIVE"); b.setUpdatedAt(LocalDateTime.now());
            when(entryMapper.selectList(any())).thenReturn(List.of(a, b));
            Map<String, Object> g = service().contextGraph("u1", null, 50);
            assertEquals(200, g.get("tokenBudget"));
            assertEquals(1, ((List<?>) g.get("memories")).size());
            assertEquals(Boolean.TRUE, g.get("truncated"));
            assertTrue(((Integer) g.get("baselineTokens")) >= 400);
            // 基线如实标注为“已取到候选不截断”（候选上限 50），不再宣称全量候选
            assertEquals("fetched_candidates_untruncated", g.get("baselineBasis"));
            assertEquals(50, g.get("candidateFetchLimit"));
            assertEquals(2, g.get("candidateCount"));
            // 无查询词时不得伪造相关性分数
            assertEquals(0.0, ((Number) g.get("relevance")).doubleValue());
            assertEquals("no_query", g.get("relevanceBasis"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void contextGraphNodesMustComeFromOntologyAndKnowledgeNotHardcoded() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            when(ontology.list(eq("OBJECT"), isNull(), eq("ACTIVE")))
                .thenReturn(List.of(Map.of("code", "OaTask"), Map.of("code", "FormDesign")));
            when(ontology.list(eq("EVENT"), isNull(), eq("ACTIVE")))
                .thenReturn(List.of(Map.of("code", "TaskCreated")));
            when(knowledge.documents("PUBLISHED"))
                .thenReturn(List.of(Map.of("docId", 9L, "title", "差旅制度", "version", 2)));

            SysMemoryEntry a = new SysMemoryEntry();
            a.setMemoryId(1L); a.setStatus("ACTIVE"); a.setContent("差旅报销标准"); a.setUpdatedAt(LocalDateTime.now());
            when(entryMapper.selectList(any())).thenReturn(List.of(a));

            Map<String, Object> g = service().contextGraph("u1", "差旅", 2000);
            Map<String, Object> nodes = (Map<String, Object>) g.get("nodes");
            assertEquals(List.of("OaTask", "FormDesign"), nodes.get("objects"));
            assertEquals(List.of("TaskCreated"), nodes.get("events"));
            List<Map<String, Object>> knowledgeNodes = (List<Map<String, Object>>) nodes.get("knowledge");
            assertEquals(1, knowledgeNodes.size());
            assertEquals("差旅制度", knowledgeNodes.get(0).get("title"));
            // 不得再出现硬编码的 OaNotice / NoticePublished / FormDesignPublished
            assertFalse(String.valueOf(nodes.get("objects")).contains("OaNotice"));
            assertFalse(String.valueOf(nodes.get("events")).contains("NoticePublished"));
            // 相关性按真实命中计算
            assertEquals(1.0, ((Number) g.get("relevance")).doubleValue());
            assertEquals("query_term_hit_ratio", g.get("relevanceBasis"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void contextGraphRelevanceShouldUseTokenHitRatioAndRecordHitAudit() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysMemoryEntry a = new SysMemoryEntry();
            a.setMemoryId(1L); a.setTenantId("000000"); a.setStatus("ACTIVE");
            a.setContent("差旅报销标准超过五百元"); a.setUpdatedAt(LocalDateTime.now());
            SysMemoryEntry b = new SysMemoryEntry();
            b.setMemoryId(2L); b.setTenantId("000000"); b.setStatus("ACTIVE");
            b.setContent("员工考勤打卡管理制度"); b.setUpdatedAt(LocalDateTime.now());
            when(entryMapper.selectList(any())).thenReturn(List.of(a, b));

            Map<String, Object> g = service().contextGraph("u1", "差旅 住宿", 2000);
            // 查询分词：差旅、住宿；a 命中 1/2、b 命中 0/2 -> 平均 0.25（旧整串 contains 得 0.0）
            assertEquals(0.25, ((Number) g.get("relevance")).doubleValue(), 1e-9);
            assertEquals("query_term_hit_ratio", g.get("relevanceBasis"));
            assertEquals(List.of("差旅", "住宿"), g.get("relevanceTerms"));
            assertEquals("cjk_bigram_or_word_token_hit_ratio_avg_per_memory", g.get("relevanceMethod"));
            Map<String, Object> trace = (Map<String, Object>) g.get("retrievalTrace");
            assertNotNull(trace.get("traceId"));
            assertEquals(List.of(1L, 2L), trace.get("hitMemoryIds"));
            ArgumentCaptor<SysMemoryAudit> audits = ArgumentCaptor.forClass(SysMemoryAudit.class);
            verify(auditMapper, times(2)).insert(audits.capture());
            for (SysMemoryAudit audit : audits.getAllValues()) {
                assertEquals("RETRIEVAL_HIT", audit.getAction());
                assertTrue(audit.getDetail().contains("traceId="));
                assertTrue(audit.getDetail().contains("src=contextGraph"));
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchShouldRecordRetrievalHitAuditAndTrace() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysMemoryEntry a = new SysMemoryEntry();
            a.setMemoryId(11L); a.setTenantId("000000"); a.setStatus("ACTIVE");
            a.setContent("差旅报销标准"); a.setUpdatedAt(LocalDateTime.now());
            when(entryMapper.selectList(any())).thenReturn(List.of(a));

            List<Map<String, Object>> out = service().search(null, "u1", "差旅报销", 10);
            assertEquals(1, out.size());
            assertEquals(Boolean.TRUE, out.get(0).get("retrievalHit"));
            assertNotNull(out.get(0).get("traceId"));
            ArgumentCaptor<SysMemoryAudit> audit = ArgumentCaptor.forClass(SysMemoryAudit.class);
            verify(auditMapper).insert(audit.capture());
            assertEquals("RETRIEVAL_HIT", audit.getValue().getAction());
            assertEquals(11L, audit.getValue().getMemoryId());
            assertEquals(1L, audit.getValue().getActor());
            assertTrue(audit.getValue().getDetail().contains("traceId="));
            assertTrue(audit.getValue().getDetail().contains("hitRatio=1.0"));
        }
    }

    @Test
    void deleteShouldRejectCrossTenantAndMissingTenantContext() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            // 跨租户：按当前租户过滤后查不到目标记忆
            when(entryMapper.selectOne(any())).thenReturn(null);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().delete(9L));
            assertTrue(ex.getMessage().contains("MEMORY_NOT_FOUND"));
            verify(entryMapper, never()).updateById(any(SysMemoryEntry.class));
            verify(auditMapper, never()).insert(any(SysMemoryAudit.class));
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn(null);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().delete(9L));
            assertTrue(ex.getMessage().contains("TENANT_CONTEXT_MISSING"));
            verify(entryMapper, never()).updateById(any(SysMemoryEntry.class));
        }
    }

    @Test
    void writeShouldApplyTtlAndMarkImmediatelyExpiredEntries() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            LocalDateTime before = LocalDateTime.now();
            Map<String, Object> noTtl = service().write(Map.of("memoryType", "WORK", "content", "无TTL记忆"));
            assertNull(noTtl.get("expiresAt"));
            Map<String, Object> withTtl = service().write(Map.of("memoryType", "WORK", "content", "带TTL记忆", "ttlSeconds", 120));
            LocalDateTime expiresAt = (LocalDateTime) withTtl.get("expiresAt");
            assertNotNull(expiresAt);
            assertTrue(expiresAt.isAfter(before) && expiresAt.isBefore(LocalDateTime.now().plusSeconds(121)));
            Map<String, Object> immediate = service().write(Map.of("memoryType", "WORK", "content", "立即过期记忆", "ttlSeconds", 0));
            LocalDateTime expiredAt = (LocalDateTime) immediate.get("expiresAt");
            assertNotNull(expiredAt);
            assertFalse(expiredAt.isAfter(LocalDateTime.now()));
            verify(auditMapper, times(3)).insert(any(SysMemoryAudit.class));
        }
    }
}
