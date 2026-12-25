package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD9OpenAgentLink;
import org.flowengine.system.domain.SysD9OpenPlugin;
import org.flowengine.system.domain.SysD9OpenWebhookSub;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD9OpenAgentLinkMapper;
import org.flowengine.system.mapper.SysD9OpenPluginMapper;
import org.flowengine.system.mapper.SysD9OpenWebhookSubMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.service.OpenApiGovernanceActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D9-04-01 开放平台：插件签名与回滚、外部 Agent 白名单、Webhook 订阅安全。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D9OpenPlatformActionServiceTest {

    @Mock SysD9OpenPluginMapper pluginMapper;
    @Mock SysD9OpenAgentLinkMapper agentLinkMapper;
    @Mock SysD9OpenWebhookSubMapper webhookSubMapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock OpenApiGovernanceActionPort openApi;

    private D9OpenPlatformActionService service() {
        D9ActionSupport support = new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper()));
        return new D9OpenPlatformActionService(pluginMapper, agentLinkMapper, webhookSubMapper, support, openApi);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private void withContext(Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:client:edit", "system:client:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            action.run();
        }
    }

    private void withReadOnlyContext(Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:client:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            action.run();
        }
    }

    @Test
    void installPluginShouldVerifySignatureStoreHashAndEmitEvent() {
        String manifest = "{\"name\":\"demo\",\"version\":\"1.0.0\"}";
        when(openApi.webhookVerify(eq(manifest), eq("platform-secret"), anyLong(), eq("v1=sig"))).thenReturn(true);
        withContext(() -> {
            Map<String, Object> out = service().installPlugin("demo", "1.0.0", manifest, "v1=sig",
                    "platform-secret", List.of("read:object", "write:task"), "req-install-1");
            assertEquals("INSTALLED", out.get("status"));
            assertEquals(false, out.get("idempotent"));
            ArgumentCaptor<SysD9OpenPlugin> cap = ArgumentCaptor.forClass(SysD9OpenPlugin.class);
            verify(pluginMapper).insert(cap.capture());
            assertEquals("demo", cap.getValue().getPluginCode());
            assertEquals("1.0.0", cap.getValue().getVersion());
            assertEquals("INSTALLED", cap.getValue().getStatus());
            assertEquals("v1=sig", cap.getValue().getSignature());
            assertEquals(new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper())).sha256(manifest),
                    cap.getValue().getManifestSha256());
            assertEquals("read:object,write:task", cap.getValue().getGrantedScopes());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9PluginInstalled", ev.getValue().getEventType());
        });
    }

    @Test
    void installPluginShouldRejectInvalidSignature() {
        when(openApi.webhookVerify(any(), any(), anyLong(), any())).thenReturn(false);
        withContext(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().installPlugin("demo", "1.0.0", "manifest", "v1=bad", "secret",
                            List.of("read:object"), "req-bad"));
            assertTrue(ex.getMessage().contains("[D9_PLUGIN_SIGNATURE_INVALID]"));
            verify(pluginMapper, never()).insert(any(SysD9OpenPlugin.class));
        });
    }

    @Test
    void installPluginShouldRejectForbiddenScope() {
        when(openApi.webhookVerify(any(), any(), anyLong(), any())).thenReturn(true);
        withContext(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().installPlugin("demo", "1.0.0", "manifest", "v1=sig", "secret",
                            List.of("read:object", "admin:all"), "req-scope"));
            assertTrue(ex.getMessage().contains("[D9_PLUGIN_SCOPE_FORBIDDEN]"));
            verify(pluginMapper, never()).insert(any(SysD9OpenPlugin.class));
        });
    }

    @Test
    void installPluginWithDuplicateRequestKeyShouldBeIdempotent() {
        when(openApi.webhookVerify(any(), any(), anyLong(), any())).thenReturn(true);
        SysD9OpenPlugin existing = new SysD9OpenPlugin();
        existing.setId(11L);
        existing.setTenantId("000000");
        existing.setPluginCode("demo");
        existing.setVersion("1.0.0");
        existing.setStatus("INSTALLED");
        existing.setManifestSha256("digest");
        existing.setGrantedScopes("read:object");
        existing.setRequestKey("req-repeat");
        when(pluginMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing);
        withContext(() -> {
            Map<String, Object> out = service().installPlugin("demo", "1.0.0", "manifest", "v1=sig", "secret",
                    List.of("read:object"), "req-repeat");
            assertEquals(11L, out.get("id"));
            assertEquals(true, out.get("idempotent"));
            verify(pluginMapper, never()).insert(any(SysD9OpenPlugin.class));
        });
    }

    @Test
    void upgradeThenUninstallShouldRollbackVersion() {
        when(openApi.webhookVerify(any(), any(), anyLong(), any())).thenReturn(true);
        SysD9OpenPlugin installed = new SysD9OpenPlugin();
        installed.setId(21L);
        installed.setTenantId("000000");
        installed.setPluginCode("demo");
        installed.setVersion("1.0.0");
        installed.setStatus("INSTALLED");
        installed.setManifestSha256("old-digest");
        installed.setSignature("v1=old");
        installed.setGrantedScopes("read:object");
        when(pluginMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null, installed);
        withContext(() -> {
            Map<String, Object> upgraded = service().upgradePlugin("demo", "2.0.0", "manifest-v2",
                    "v1=sig2", "secret", "req-upgrade");
            assertEquals("UPGRADED", upgraded.get("status"));
            assertEquals("2.0.0", upgraded.get("version"));
            assertEquals("1.0.0", upgraded.get("previousVersion"));
            ArgumentCaptor<SysD9OpenPlugin> upCap = ArgumentCaptor.forClass(SysD9OpenPlugin.class);
            verify(pluginMapper).updateById(upCap.capture());
            assertEquals("UPGRADED", upCap.getValue().getStatus());
            assertEquals("1.0.0", upCap.getValue().getPreviousVersion());
            ArgumentCaptor<SysEventOutbox> upEv = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(upEv.capture());
            assertEquals("D9PluginUpgraded", upEv.getValue().getEventType());

            installed.setVersion("2.0.0");
            installed.setPreviousVersion("1.0.0");
            installed.setStatus("UPGRADED");
            installed.setRequestKey(null);
            when(pluginMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null, installed);
            Map<String, Object> removed = service().uninstallPlugin("demo", "req-uninstall");
            assertEquals("UNINSTALLED", removed.get("status"));
            assertEquals("1.0.0", removed.get("version"));
            assertEquals(true, removed.get("rolledBack"));
            ArgumentCaptor<SysD9OpenPlugin> unCap = ArgumentCaptor.forClass(SysD9OpenPlugin.class);
            verify(pluginMapper, org.mockito.Mockito.times(2)).updateById(unCap.capture());
            assertEquals("UNINSTALLED", unCap.getAllValues().get(1).getStatus());
            assertEquals("1.0.0", unCap.getAllValues().get(1).getVersion());
            ArgumentCaptor<SysEventOutbox> unEv = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper, org.mockito.Mockito.times(2)).insert(unEv.capture());
            assertEquals("D9PluginUninstalled", unEv.getAllValues().get(1).getEventType());
        });
    }

    @Test
    void registerAgentShouldRejectForbiddenActionAndInvalidQuota() {
        withContext(() -> {
            when(openApi.authenticate("key-1")).thenReturn(Map.of("tenantId", "000000"));
            ServiceException badAction = assertThrows(ServiceException.class,
                    () -> service().registerAgent("MCP", "agent-1", List.of("system:user:delete"), 60, "key-1"));
            assertTrue(badAction.getMessage().contains("[D9_OPEN_ACTION_FORBIDDEN]"));
            ServiceException badQuota = assertThrows(ServiceException.class,
                    () -> service().registerAgent("MCP", "agent-1", List.of("collab-task.list"), 0, "key-1"));
            assertTrue(badQuota.getMessage().contains("[D9_OPEN_QUOTA_INVALID]"));
            verify(agentLinkMapper, never()).insert(any(SysD9OpenAgentLink.class));
        });
    }

    @Test
    void registerAgentShouldPersistActivePolicyAndEmitEvent() {
        withContext(() -> {
            when(openApi.authenticate("key-1")).thenReturn(Map.of("tenantId", "000000"));
            Map<String, Object> out = service().registerAgent("mcp", "agent-1",
                    List.of("collab-task.list", "collab-task.create"), 120, "key-1");
            assertEquals("MCP", out.get("protocol"));
            assertEquals(120, out.get("quotaPerMin"));
            ArgumentCaptor<SysD9OpenAgentLink> cap = ArgumentCaptor.forClass(SysD9OpenAgentLink.class);
            verify(agentLinkMapper).insert(cap.capture());
            assertEquals("ACTIVE", cap.getValue().getStatus());
            assertEquals("collab-task.list,collab-task.create", cap.getValue().getAllowedActions());
            assertEquals("MCP", cap.getValue().getProtocol());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9AgentRegistered", ev.getValue().getEventType());
        });
    }

    @Test
    void invokeMcpShouldDispatchWhitelistedActionAndRejectForbidden() {
        SysD9OpenAgentLink link = new SysD9OpenAgentLink();
        link.setId(31L);
        link.setTenantId("000000");
        link.setProtocol("MCP");
        link.setAgentId("agent-1");
        link.setAllowedActions("collab-task.list");
        link.setQuotaPerMin(60);
        link.setStatus("ACTIVE");
        withContext(() -> {
            when(openApi.authenticate("key-1")).thenReturn(Map.of("tenantId", "000000"));
            when(agentLinkMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(link);
            Map<String, Object> out = service().invokeMcp("key-1", "agent-1", "collab-task.list", Map.of("page", 1));
            assertEquals("MCP", out.get("protocol"));
            assertEquals(true, out.get("dispatched"));
            assertEquals("tenant-isolated:hermetic-action", out.get("policy"));
            assertEquals("000000", out.get("tenantId"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9ExternalAgentInvoked", ev.getValue().getEventType());

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().invokeMcp("key-1", "agent-1", "collab-task.create", Map.of()));
            assertTrue(ex.getMessage().contains("[D9_OPEN_ACTION_FORBIDDEN]"));
        });
    }

    @Test
    void delegateA2aShouldRejectCrossTenantApiKey() {
        withContext(() -> {
            when(openApi.authenticate("other-tenant-key")).thenReturn(Map.of("tenantId", "999999"));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().delegateA2a("other-tenant-key", "agent-1", "collab-task.list", Map.of()));
            assertTrue(ex.getMessage().contains("[D9_OPEN_TENANT_MISMATCH]"));
            verify(agentLinkMapper, never()).selectOne(any(LambdaQueryWrapper.class));
        });
    }

    @Test
    void subscribeWebhookShouldHashSecretAndReturnSignatureSample() {
        Map<String, Object> sample = Map.of("signature", "v1=abc", "algorithm", "HmacSHA256");
        when(openApi.webhookSign(eq("wh-1"), eq("event.created"), eq("s3cr3t"), anyLong())).thenReturn(sample);
        withContext(() -> {
            Map<String, Object> out = service().subscribeWebhook("wh-1", "event.created",
                    "https://hooks.example.com/callback", "s3cr3t");
            assertEquals("X-D9-Signature: v1=abc", out.get("signatureHeader"));
            assertEquals(sample, out.get("signatureSample"));
            ArgumentCaptor<SysD9OpenWebhookSub> cap = ArgumentCaptor.forClass(SysD9OpenWebhookSub.class);
            verify(webhookSubMapper).insert(cap.capture());
            assertEquals(new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper())).sha256("s3cr3t"),
                    cap.getValue().getSecretHash());
            assertEquals("https://hooks.example.com/callback", cap.getValue().getTargetUrl());
            assertEquals("ACTIVE", cap.getValue().getStatus());
            assertFalse(cap.getValue().getSecretHash().contains("s3cr3t"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9WebhookSubscribed", ev.getValue().getEventType());
        });
    }

    @Test
    void subscribeWebhookShouldRejectInternalOrPlainHttpTarget() {
        withContext(() -> {
            for (String url : List.of("http://hooks.example.com/cb", "https://127.0.0.1/cb",
                    "https://localhost/cb", "https://10.0.0.8/cb", "https://192.168.1.8/cb",
                    "https://169.254.169.254/cb")) {
                ServiceException ex = assertThrows(ServiceException.class,
                        () -> service().subscribeWebhook("wh-bad", "event.created", url, "s3cr3t"),
                        url);
                assertTrue(ex.getMessage().contains("[D9_WEBHOOK_URL_INVALID]"));
            }
            verify(webhookSubMapper, never()).insert(any(SysD9OpenWebhookSub.class));
        });
    }

    @Test
    void listPluginsShouldNotExposeSignatureOrSecret() {
        SysD9OpenPlugin row = new SysD9OpenPlugin();
        row.setId(41L);
        row.setTenantId("000000");
        row.setPluginCode("demo");
        row.setVersion("1.0.0");
        row.setStatus("INSTALLED");
        row.setManifestSha256("digest");
        row.setSignature("v1=secret-signature");
        row.setGrantedScopes("read:object");
        when(pluginMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(row));
        withReadOnlyContext(() -> {
            Map<String, Object> out = service().listPlugins();
            assertEquals("000000", out.get("tenantId"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> plugins = (List<Map<String, Object>>) out.get("plugins");
            assertEquals(1, plugins.size());
            assertEquals("demo", plugins.get(0).get("pluginCode"));
            assertFalse(plugins.get(0).containsKey("signature"));
            assertFalse(plugins.get(0).containsKey("secret"));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        });
    }

    @Test
    void writeOperationWithoutEditPermissionShouldBeForbidden() {
        withReadOnlyContext(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().uninstallPlugin("demo", "req-denied"));
            assertTrue(ex.getMessage().contains("[D8_FORBIDDEN]"));
            verify(pluginMapper, never()).updateById(any(SysD9OpenPlugin.class));
        });
    }
}
