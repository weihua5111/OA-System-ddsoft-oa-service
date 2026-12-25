package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD9OpenAgentLink;
import org.flowengine.system.domain.SysD9OpenPlugin;
import org.flowengine.system.domain.SysD9OpenWebhookSub;
import org.flowengine.system.mapper.SysD9OpenAgentLinkMapper;
import org.flowengine.system.mapper.SysD9OpenPluginMapper;
import org.flowengine.system.mapper.SysD9OpenWebhookSubMapper;
import org.flowengine.system.service.D9OpenPlatformActionPort;
import org.flowengine.system.service.OpenApiGovernanceActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 开放平台治理：插件签名与版本回滚、外部 Agent 白名单调度、Webhook 订阅。 */
@Service
@RequiredArgsConstructor
public class D9OpenPlatformActionService implements D9OpenPlatformActionPort {

    private static final Set<String> ALLOWED_SCOPES = Set.of(
            "read:object", "write:task", "read:notice", "notify:webhook");
    private static final Set<String> ALLOWED_ACTIONS = Set.of(
            "collab-task.list", "collab-task.create", "d9.open.webhook.subscribe", "d9.mobile.workbench.query");
    private static final Set<String> PROTOCOLS = Set.of("MCP", "A2A");
    private static final Set<String> ACTIVE_STATUSES = Set.of("INSTALLED", "UPGRADED");

    private final SysD9OpenPluginMapper pluginMapper;
    private final SysD9OpenAgentLinkMapper agentLinkMapper;
    private final SysD9OpenWebhookSubMapper webhookSubMapper;
    private final D9ActionSupport support;
    private final OpenApiGovernanceActionPort openApi;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> installPlugin(String pluginCode, String version, String manifest, String signature,
                                             String secret, List<String> scopes, String requestKey) {
        String tenantId = support.requirePermission("system:client:edit");
        String key = support.requireRequestKey(requestKey);
        String code = support.requireNonBlank(pluginCode, "pluginCode");
        String ver = support.requireNonBlank(version, "version");
        support.requireNonBlank(manifest, "manifest");
        String sig = support.requireNonBlank(signature, "signature");
        String sec = support.requireNonBlank(secret, "secret");
        // 签名校验先于幂等返回，避免复用幂等键掩盖被篡改的清单；载荷保留清单原文
        verifyPluginSignature(manifest, sec, sig);
        List<String> cleanScopes = requireScopes(scopes);

        SysD9OpenPlugin byKey = pluginMapper.selectOne(new LambdaQueryWrapper<SysD9OpenPlugin>()
                .eq(SysD9OpenPlugin::getTenantId, tenantId)
                .eq(SysD9OpenPlugin::getRequestKey, key)
                .last("LIMIT 1"));
        if (byKey != null) {
            return pluginResult(byKey, cleanScopes, true);
        }
        SysD9OpenPlugin active = findActivePlugin(tenantId, code);
        if (active != null) {
            throw new ServiceException("[D9_PLUGIN_ALREADY_INSTALLED] 插件已安装，请走升级流程");
        }
        String digest = support.sha256(manifest);
        LocalDateTime now = LocalDateTime.now();
        SysD9OpenPlugin row = new SysD9OpenPlugin();
        row.setTenantId(tenantId);
        row.setPluginCode(code);
        row.setVersion(ver);
        row.setStatus("INSTALLED");
        row.setManifestSha256(digest);
        row.setSignature(sig);
        row.setGrantedScopes(String.join(",", cleanScopes));
        row.setRequestKey(key);
        row.setInstalledBy(support.actorId());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        pluginMapper.insert(row);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("pluginCode", code);
        body.put("version", ver);
        body.put("status", "INSTALLED");
        body.put("manifestSha256", digest);
        body.put("grantedScopes", row.getGrantedScopes());
        support.appendEvent("D9PluginInstalled", "D9OpenPlugin", String.valueOf(row.getId()), tenantId, body);
        return pluginResult(row, cleanScopes, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> upgradePlugin(String pluginCode, String version, String manifest, String signature,
                                             String secret, String requestKey) {
        String tenantId = support.requirePermission("system:client:edit");
        String key = support.requireRequestKey(requestKey);
        String code = support.requireNonBlank(pluginCode, "pluginCode");
        String ver = support.requireNonBlank(version, "version");
        support.requireNonBlank(manifest, "manifest");
        String sig = support.requireNonBlank(signature, "signature");
        String sec = support.requireNonBlank(secret, "secret");
        verifyPluginSignature(manifest, sec, sig);

        SysD9OpenPlugin byKey = pluginMapper.selectOne(new LambdaQueryWrapper<SysD9OpenPlugin>()
                .eq(SysD9OpenPlugin::getTenantId, tenantId)
                .eq(SysD9OpenPlugin::getRequestKey, key)
                .last("LIMIT 1"));
        if (byKey != null) {
            return pluginResult(byKey, scopesOf(byKey), true);
        }
        SysD9OpenPlugin active = findActivePlugin(tenantId, code);
        if (active == null) {
            throw new ServiceException("[D9_PLUGIN_NOT_FOUND] 插件未安装或已卸载");
        }
        String previous = active.getVersion();
        String digest = support.sha256(manifest);
        active.setPreviousVersion(previous);
        active.setVersion(ver);
        active.setStatus("UPGRADED");
        active.setManifestSha256(digest);
        active.setSignature(sig);
        active.setRequestKey(key);
        active.setUpdatedAt(LocalDateTime.now());
        pluginMapper.updateById(active);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("pluginCode", code);
        body.put("previousVersion", previous);
        body.put("version", ver);
        body.put("status", "UPGRADED");
        body.put("manifestSha256", digest);
        support.appendEvent("D9PluginUpgraded", "D9OpenPlugin", String.valueOf(active.getId()), tenantId, body);
        Map<String, Object> out = pluginResult(active, scopesOf(active), false);
        out.put("previousVersion", previous);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> uninstallPlugin(String pluginCode, String requestKey) {
        String tenantId = support.requirePermission("system:client:edit");
        String key = support.requireRequestKey(requestKey);
        String code = support.requireNonBlank(pluginCode, "pluginCode");

        SysD9OpenPlugin byKey = pluginMapper.selectOne(new LambdaQueryWrapper<SysD9OpenPlugin>()
                .eq(SysD9OpenPlugin::getTenantId, tenantId)
                .eq(SysD9OpenPlugin::getRequestKey, key)
                .last("LIMIT 1"));
        if (byKey != null && "UNINSTALLED".equals(byKey.getStatus())) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", byKey.getId());
            out.put("pluginCode", byKey.getPluginCode());
            out.put("status", byKey.getStatus());
            out.put("version", byKey.getVersion());
            out.put("idempotent", true);
            return out;
        }
        SysD9OpenPlugin active = findActivePlugin(tenantId, code);
        if (active == null) {
            throw new ServiceException("[D9_PLUGIN_NOT_FOUND] 插件未安装或已卸载");
        }
        String oldVersion = active.getVersion();
        String previous = active.getPreviousVersion();
        boolean rolledBack = previous != null && !previous.isBlank();
        active.setStatus("UNINSTALLED");
        active.setRequestKey(key);
        if (rolledBack) {
            active.setVersion(previous);
            active.setPreviousVersion(null);
        }
        active.setUpdatedAt(LocalDateTime.now());
        pluginMapper.updateById(active);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("pluginCode", code);
        body.put("status", "UNINSTALLED");
        body.put("uninstalledVersion", oldVersion);
        body.put("rolledBack", rolledBack);
        body.put("version", active.getVersion());
        support.appendEvent("D9PluginUninstalled", "D9OpenPlugin", String.valueOf(active.getId()), tenantId, body);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", active.getId());
        out.put("pluginCode", code);
        out.put("status", "UNINSTALLED");
        out.put("version", active.getVersion());
        out.put("rolledBack", rolledBack);
        out.put("idempotent", false);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> registerAgent(String protocol, String agentId, List<String> allowedActions,
                                             Integer quotaPerMin, String apiKey) {
        String tenantId = support.requirePermission("system:client:edit");
        requireTenantOfKey(apiKey, tenantId);
        String proto = normalizeProtocol(protocol);
        String agent = support.requireNonBlank(agentId, "agentId");
        List<String> actions = requireActions(allowedActions);
        if (quotaPerMin == null || quotaPerMin < 1 || quotaPerMin > 600) {
            throw new ServiceException("[D9_OPEN_QUOTA_INVALID] quotaPerMin 必须为 1~600");
        }
        String joined = String.join(",", actions);
        SysD9OpenAgentLink row = agentLinkMapper.selectOne(new LambdaQueryWrapper<SysD9OpenAgentLink>()
                .eq(SysD9OpenAgentLink::getTenantId, tenantId)
                .eq(SysD9OpenAgentLink::getProtocol, proto)
                .eq(SysD9OpenAgentLink::getAgentId, agent)
                .last("LIMIT 1"));
        if (row == null) {
            row = new SysD9OpenAgentLink();
            row.setTenantId(tenantId);
            row.setProtocol(proto);
            row.setAgentId(agent);
            row.setStatus("ACTIVE");
            row.setCreatedAt(LocalDateTime.now());
        }
        row.setAllowedActions(joined);
        row.setQuotaPerMin(quotaPerMin);
        row.setStatus("ACTIVE");
        if (row.getId() == null) {
            agentLinkMapper.insert(row);
        } else {
            agentLinkMapper.updateById(row);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("protocol", proto);
        body.put("agentId", agent);
        body.put("allowedActions", joined);
        body.put("quotaPerMin", quotaPerMin);
        body.put("status", "ACTIVE");
        support.appendEvent("D9AgentRegistered", "D9OpenAgentLink", String.valueOf(row.getId()), tenantId, body);

        Map<String, Object> out = new LinkedHashMap<>(body);
        out.put("id", row.getId());
        out.put("tenantId", tenantId);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> invokeMcp(String apiKey, String agentId, String action, Map<String, Object> params) {
        return executeExternalAction(apiKey, agentId, action, params, "MCP");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> delegateA2a(String apiKey, String agentId, String action, Map<String, Object> params) {
        return executeExternalAction(apiKey, agentId, action, params, "A2A");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> subscribeWebhook(String webhookId, String eventTypes, String targetUrl, String secret) {
        String tenantId = support.requirePermission("system:client:edit");
        String id = support.requireNonBlank(webhookId, "webhookId");
        String events = support.requireNonBlank(eventTypes, "eventTypes");
        String url = requirePublicHttpsUrl(targetUrl);
        String sec = support.requireNonBlank(secret, "secret");
        String digest = support.sha256(sec);

        SysD9OpenWebhookSub row = webhookSubMapper.selectOne(new LambdaQueryWrapper<SysD9OpenWebhookSub>()
                .eq(SysD9OpenWebhookSub::getTenantId, tenantId)
                .eq(SysD9OpenWebhookSub::getWebhookId, id)
                .last("LIMIT 1"));
        if (row == null) {
            row = new SysD9OpenWebhookSub();
            row.setTenantId(tenantId);
            row.setWebhookId(id);
            row.setStatus("ACTIVE");
            row.setCreatedAt(LocalDateTime.now());
        }
        row.setEventTypes(events);
        row.setTargetUrl(url);
        row.setSecretHash(digest);
        row.setStatus("ACTIVE");
        if (row.getId() == null) {
            webhookSubMapper.insert(row);
        } else {
            webhookSubMapper.updateById(row);
        }
        // 返回签名头样例供联调，明文密钥本身不落库、不回显
        Map<String, Object> sample = openApi.webhookSign(id, events, sec, Instant.now().getEpochSecond());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("webhookId", id);
        body.put("eventTypes", events);
        body.put("targetUrl", url);
        body.put("status", "ACTIVE");
        support.appendEvent("D9WebhookSubscribed", "D9OpenWebhookSub", String.valueOf(row.getId()), tenantId, body);
        Object signature = sample == null ? null : sample.get("signature");
        Map<String, Object> out = new LinkedHashMap<>(body);
        out.put("id", row.getId());
        out.put("secretHash", digest);
        out.put("signatureSample", sample);
        out.put("signatureHeader", signature == null ? null : "X-D9-Signature: " + signature);
        return out;
    }

    @Override
    public Map<String, Object> listPlugins() {
        String tenantId = support.requirePermission("system:client:query");
        List<SysD9OpenPlugin> rows = pluginMapper.selectList(new LambdaQueryWrapper<SysD9OpenPlugin>()
                .eq(SysD9OpenPlugin::getTenantId, tenantId)
                .orderByDesc(SysD9OpenPlugin::getCreatedAt));
        List<Map<String, Object>> safe = new ArrayList<>();
        for (SysD9OpenPlugin row : rows) {
            safe.add(pluginResult(row, scopesOf(row), false));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenantId);
        out.put("plugins", safe);
        return out;
    }

    private Map<String, Object> executeExternalAction(String apiKey, String agentId, String action,
                                                      Map<String, Object> params, String protocol) {
        String tenantId = support.requirePermission("system:client:edit");
        requireTenantOfKey(apiKey, tenantId);
        String agent = support.requireNonBlank(agentId, "agentId");
        String act = support.requireNonBlank(action, "action");
        SysD9OpenAgentLink link = agentLinkMapper.selectOne(new LambdaQueryWrapper<SysD9OpenAgentLink>()
                .eq(SysD9OpenAgentLink::getTenantId, tenantId)
                .eq(SysD9OpenAgentLink::getProtocol, protocol)
                .eq(SysD9OpenAgentLink::getAgentId, agent)
                .eq(SysD9OpenAgentLink::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (link == null) {
            throw new ServiceException("[D9_OPEN_AGENT_NOT_FOUND] 外部 Agent 未注册或已停用");
        }
        Set<String> allowed = new HashSet<>(scopesOf(link.getAllowedActions()));
        if (!ALLOWED_ACTIONS.contains(act) || !allowed.contains(act)) {
            throw new ServiceException("[D9_OPEN_ACTION_FORBIDDEN] Action 不在平台或 Agent 白名单内");
        }
        // 仅做策略派发留痕，不执行外部代码、不拼接任何动态查询
        Map<String, Object> safeParams = params == null ? Collections.emptyMap() : new LinkedHashMap<>(params);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenantId);
        out.put("protocol", protocol);
        out.put("agentId", agent);
        out.put("action", act);
        out.put("dispatched", true);
        out.put("params", safeParams);
        out.put("policy", "tenant-isolated:hermetic-action");
        support.appendEvent("D9ExternalAgentInvoked", "D9OpenAgentLink", String.valueOf(link.getId()), tenantId,
                Map.of("protocol", protocol, "agentId", agent, "action", act,
                        "policy", "tenant-isolated:hermetic-action"));
        return out;
    }

    private void verifyPluginSignature(String manifest, String secret, String signature) {
        try {
            long now = Instant.now().getEpochSecond();
            if (!openApi.webhookVerify(manifest, secret, now, signature)) {
                throw new ServiceException("[D9_PLUGIN_SIGNATURE_INVALID] 插件清单签名校验失败");
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("[D9_PLUGIN_SIGNATURE_INVALID] 插件清单签名校验异常");
        }
    }

    private void requireTenantOfKey(String apiKey, String tenantId) {
        Map<String, Object> auth = openApi.authenticate(apiKey);
        Object keyTenant = auth == null ? null : auth.get("tenantId");
        if (keyTenant == null || !tenantId.equals(String.valueOf(keyTenant))) {
            throw new ServiceException("[D9_OPEN_TENANT_MISMATCH] API Key 与当前租户不一致");
        }
    }

    private SysD9OpenPlugin findActivePlugin(String tenantId, String code) {
        return pluginMapper.selectOne(new LambdaQueryWrapper<SysD9OpenPlugin>()
                .eq(SysD9OpenPlugin::getTenantId, tenantId)
                .eq(SysD9OpenPlugin::getPluginCode, code)
                .in(SysD9OpenPlugin::getStatus, ACTIVE_STATUSES)
                .last("LIMIT 1"));
    }

    private List<String> requireScopes(List<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            throw new ServiceException("[D9_PLUGIN_SCOPE_FORBIDDEN] scopes 不能为空");
        }
        Set<String> clean = new LinkedHashSet<>();
        for (String item : scopes) {
            String scope = support.requireNonBlank(item, "scope");
            if (!ALLOWED_SCOPES.contains(scope)) {
                throw new ServiceException("[D9_PLUGIN_SCOPE_FORBIDDEN] 越权 scope: " + scope);
            }
            clean.add(scope);
        }
        return new ArrayList<>(clean);
    }

    private List<String> requireActions(List<String> actions) {
        if (actions == null || actions.isEmpty()) {
            throw new ServiceException("[D9_OPEN_ACTION_FORBIDDEN] allowedActions 不能为空");
        }
        Set<String> clean = new LinkedHashSet<>();
        for (String item : actions) {
            String action = support.requireNonBlank(item, "allowedActions");
            if (!ALLOWED_ACTIONS.contains(action)) {
                throw new ServiceException("[D9_OPEN_ACTION_FORBIDDEN] 越权 Action: " + action);
            }
            clean.add(action);
        }
        return new ArrayList<>(clean);
    }

    private String normalizeProtocol(String protocol) {
        String text = support.requireNonBlank(protocol, "protocol").toUpperCase(Locale.ROOT);
        if (!PROTOCOLS.contains(text)) {
            throw new ServiceException("[D9_OPEN_PROTOCOL_INVALID] protocol 仅支持 MCP/A2A");
        }
        return text;
    }

    private String requirePublicHttpsUrl(String targetUrl) {
        String url = support.requireNonBlank(targetUrl, "targetUrl").trim();
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new ServiceException("[D9_WEBHOOK_URL_INVALID] targetUrl 格式非法");
        }
        String host = uri.getHost();
        String lowerHost = host == null ? "" : host.toLowerCase(Locale.ROOT);
        boolean internal = lowerHost.isEmpty()
                || "localhost".equals(lowerHost)
                || lowerHost.startsWith("127.")
                || lowerHost.startsWith("10.")
                || lowerHost.startsWith("192.168.")
                || lowerHost.startsWith("169.254.")
                || lowerHost.startsWith("0.0.0.0")
                || lowerHost.startsWith("[::1]")
                || "::1".equals(lowerHost)
                || lowerHost.endsWith(".local")
                || lowerHost.endsWith(".internal");
        if (!"https".equalsIgnoreCase(uri.getScheme()) || internal) {
            throw new ServiceException("[D9_WEBHOOK_URL_INVALID] targetUrl 必须为公网 https 地址");
        }
        return url;
    }

    private Map<String, Object> pluginResult(SysD9OpenPlugin row, List<String> scopes, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("pluginCode", row.getPluginCode());
        out.put("version", row.getVersion());
        out.put("previousVersion", row.getPreviousVersion());
        out.put("status", row.getStatus());
        out.put("manifestSha256", row.getManifestSha256());
        out.put("grantedScopes", scopes);
        out.put("installedBy", row.getInstalledBy());
        out.put("createdAt", row.getCreatedAt());
        out.put("updatedAt", row.getUpdatedAt());
        out.put("idempotent", idempotent);
        return out;
    }

    private List<String> scopesOf(SysD9OpenPlugin row) {
        return scopesOf(row.getGrantedScopes());
    }

    private List<String> scopesOf(String joined) {
        if (joined == null || joined.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(joined.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
