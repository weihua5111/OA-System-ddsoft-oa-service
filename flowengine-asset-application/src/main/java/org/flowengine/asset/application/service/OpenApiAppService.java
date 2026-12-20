package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.ApiKeyCreatedVO;
import org.flowengine.asset.application.dto.F0OperationDTOs.ApiKeyRow;
import org.flowengine.asset.application.dto.F0OperationDTOs.IntegrationSaveDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.StatusDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.WebhookSaveDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.WebhookResultDTO;
import org.flowengine.asset.application.vo.F0OperationVOs.WebhookResultVO;
import org.flowengine.asset.application.vo.ApiCallLogVO;
import org.flowengine.asset.application.vo.ApiKeyVO;
import org.flowengine.asset.application.vo.IntegrationConfigVO;
import org.flowengine.asset.application.vo.WebhookSubVO;
import org.flowengine.asset.domain.model.entity.AssetApiCallLog;
import org.flowengine.asset.domain.model.entity.AssetApiKey;
import org.flowengine.asset.domain.model.entity.AssetIntegrationConfig;
import org.flowengine.asset.domain.model.entity.AssetWebhookSub;
import org.flowengine.asset.domain.model.query.ApiCallLogQuery;
import org.flowengine.asset.domain.model.query.ApiKeyQuery;
import org.flowengine.asset.domain.model.query.IntegrationConfigQuery;
import org.flowengine.asset.domain.model.query.WebhookSubQuery;
import org.flowengine.asset.domain.model.repository.AssetApiCallLogRepository;
import org.flowengine.asset.domain.model.repository.AssetApiKeyRepository;
import org.flowengine.asset.domain.model.repository.AssetIntegrationConfigRepository;
import org.flowengine.asset.domain.model.repository.AssetWebhookSubRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-1 开放集成编排。为什么密钥创建与查询分离：明文只在创建时返回一次，
 * 之后任何查询接口都不再暴露密钥，避免从管理端二次泄露。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OpenApiAppService {

    private final AssetApiKeyRepository keyRepository;
    private final AssetWebhookSubRepository webhookRepository;
    private final AssetApiCallLogRepository logRepository;
    private final AssetIntegrationConfigRepository configRepository;
    private final AssetLogWriter logWriter;
    private final WebhookDispatcher webhookDispatcher;

    // ---------- API Key ----------
    public PageResult<ApiKeyVO> keyPage(AssetContext ctx, int pageNum, int pageSize, ApiKeyQuery query) {
        return F0Page.map(keyRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query), F0Assembler::apiKey);
    }

    public ApiKeyCreatedVO createKey(AssetContext ctx, ApiKeyRow dto) {
        String accessKey = F0Crypto.newAccessKey(ctx.tenantId());
        String secret = F0Crypto.newSecret();
        AssetApiKey key = new AssetApiKey();
        key.setTenantId(ctx.tenantId());
        key.setAccessKey(accessKey);
        key.setSecretHash(F0Crypto.sha256(secret));
        key.setKeyName(dto.keyName());
        key.setStatus(F0Policies.KEY_ACTIVE);
        key.setScopes(dto.scopes() == null || dto.scopes().isBlank() ? "asset.read" : dto.scopes());
        key.setExpireAt(parseDate(dto.expireAt()));
        key.setRemark(dto.remark());
        key.setCreateBy(ctx.userId());
        key.setCreateTime(LocalDateTime.now());
        AssetApiKey saved = keyRepository.save(key);
        logWriter.audit(ctx, "fe_asset_api_key", saved.getId(), "ADD", Map.of(), keyFields(saved));
        return new ApiKeyCreatedVO(String.valueOf(saved.getId()), accessKey, secret);
    }

    public ApiKeyVO changeKeyStatus(AssetContext ctx, String id, StatusDTO dto) {
        F0Policies.assertKeyMutable(dto.status());
        AssetApiKey key = requireKey(ctx, id);
        Map<String, Object> before = keyFields(key);
        key.setStatus(dto.status());
        key.setUpdateBy(ctx.userId());
        key.setUpdateTime(LocalDateTime.now());
        AssetApiKey saved = keyRepository.save(key);
        logWriter.audit(ctx, "fe_asset_api_key", saved.getId(), "STATUS", before, keyFields(saved));
        return F0Assembler.apiKey(saved);
    }

    public void removeKey(AssetContext ctx, String id) {
        AssetApiKey key = requireKey(ctx, id);
        logWriter.audit(ctx, "fe_asset_api_key", key.getId(), "REMOVE", keyFields(key), Map.of());
        // 逻辑删除：走 RevisionWriter 条件更新，避免物理删除破坏审计
        key.setDelFlag("1");
        keyRepository.save(key);
    }

    /** 供 API Key 拦截器调用：校验凭据，成功返回租户与 KeyId，失败抛 401 业务异常。 */
    public AuthResult authenticate(String accessKey, String secret) {
        String tenant = F0Crypto.tenantOf(accessKey);
        if (tenant == null) {
            throw new ServiceException("[ASSET_011] 401 无效的 API Key 格式");
        }
        AssetApiKey key = keyRepository.findByAccessKey(tenant, accessKey)
                .orElseThrow(() -> new ServiceException("[ASSET_011] 401 API Key 不存在"));
        if (!F0Policies.KEY_ACTIVE.equals(key.getStatus())) {
            throw new ServiceException("[ASSET_011] 401 API Key 已禁用");
        }
        if (key.getExpireAt() != null && key.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new ServiceException("[ASSET_011] 401 API Key 已过期");
        }
        if (!F0Crypto.safeEquals(F0Crypto.sha256(secret), key.getSecretHash())) {
            throw new ServiceException("[ASSET_011] 401 API Key 密钥错误");
        }
        key.setLastUsedAt(LocalDateTime.now());
        keyRepository.save(key);
        return new AuthResult(tenant, String.valueOf(key.getId()), key.getScopes());
    }

    public record AuthResult(String tenantId, String keyId, String scopes) {}

    /** 校验 Key 是否具备某个作用域；外部 API 按所需能力逐个校验。 */
    public void assertScopeOnce(AuthResult auth, String required) {
        F0Policies.assertScopeAllowed(auth.scopes(), required);
    }

    public void recordCall(String tenant, String accessKey, String path, String method, String ip,
                           String params, int code, long costMs, boolean success, String error) {
        AssetApiCallLog log = new AssetApiCallLog();
        log.setTenantId(tenant);
        log.setAccessKey(accessKey);
        log.setApiPath(path);
        log.setHttpMethod(method);
        log.setRequestIp(ip);
        log.setRequestParams(params);
        log.setResponseCode(code);
        log.setCostMs(costMs);
        log.setSuccessFlag(success ? "1" : "0");
        log.setErrorMsg(error);
        log.setCallTime(LocalDateTime.now());
        log.setCreateBy(0L);
        log.setCreateTime(LocalDateTime.now());
        logRepository.save(log);
    }

    public PageResult<ApiCallLogVO> logPage(AssetContext ctx, int pageNum, int pageSize, ApiCallLogQuery query) {
        return F0Page.map(logRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query), F0Assembler::apiCallLog);
    }

    // ---------- Webhook ----------
    public PageResult<WebhookSubVO> webhookPage(AssetContext ctx, int pageNum, int pageSize, WebhookSubQuery query) {
        return F0Page.map(webhookRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query), F0Assembler::webhookSub);
    }

    public WebhookSubVO createWebhook(AssetContext ctx, WebhookSaveDTO dto) {
        if (dto.subName() == null || dto.subName().isBlank() || dto.endpointUrl() == null || dto.endpointUrl().isBlank()) {
            throw new ServiceException("[ASSET_001] 订阅名称与回调地址不能为空");
        }
        AssetWebhookSub sub = new AssetWebhookSub();
        sub.setTenantId(ctx.tenantId());
        sub.setSubName(dto.subName());
        sub.setEventTypes(dto.eventTypes() == null ? "*" : dto.eventTypes());
        sub.setEndpointUrl(dto.endpointUrl());
        sub.setSecret(dto.secret());
        sub.setStatus(F0Policies.KEY_ACTIVE);
        sub.setFailCount(0);
        sub.setRemark(dto.remark());
        sub.setCreateBy(ctx.userId());
        sub.setCreateTime(LocalDateTime.now());
        AssetWebhookSub saved = webhookRepository.save(sub);
        logWriter.audit(ctx, "fe_asset_webhook_subscription", saved.getId(), "ADD", Map.of(), Map.of("subName", saved.getSubName()));
        return F0Assembler.webhookSub(saved);
    }

    public WebhookSubVO changeWebhookStatus(AssetContext ctx, String id, StatusDTO dto) {
        F0Policies.assertKeyMutable(dto.status());
        AssetWebhookSub sub = webhookRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 订阅不存在"));
        Map<String, Object> before = Map.of("status", sub.getStatus());
        sub.setStatus(dto.status());
        sub.setUpdateBy(ctx.userId());
        sub.setUpdateTime(LocalDateTime.now());
        AssetWebhookSub saved = webhookRepository.save(sub);
        logWriter.audit(ctx, "fe_asset_webhook_subscription", saved.getId(), "STATUS", before, Map.of("status", saved.getStatus()));
        return F0Assembler.webhookSub(saved);
    }

    /** 手动触发一次事件推送，便于前端「测试推送」按钮验证联通性。 */
    public WebhookResultVO push(AssetContext ctx, WebhookResultDTO dto) {
        return webhookDispatcher.dispatch(ctx, dto.eventType(), dto.payload());
    }

    // ---------- 集成配置 ----------
    public PageResult<IntegrationConfigVO> configPage(AssetContext ctx, int pageNum, int pageSize, IntegrationConfigQuery query) {
        return F0Page.map(configRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query), c -> maskConfig(F0Assembler.integrationConfig(c)));
    }

    public IntegrationConfigVO saveConfig(AssetContext ctx, IntegrationSaveDTO dto) {
        AssetIntegrationConfig config = new AssetIntegrationConfig();
        config.setTenantId(ctx.tenantId());
        config.setConfigCode(dto.configCode());
        config.setConfigName(dto.configName());
        config.setIntegrationType(dto.integrationType());
        config.setEndpointUrl(dto.endpointUrl());
        config.setAuthConfig(dto.authConfig());
        config.setStatus(F0Policies.KEY_ACTIVE);
        config.setRemark(dto.remark());
        config.setCreateBy(ctx.userId());
        config.setCreateTime(LocalDateTime.now());
        AssetIntegrationConfig saved = configRepository.save(config);
        logWriter.audit(ctx, "fe_asset_integration_config", saved.getId(), "ADD", Map.of(), Map.of("configCode", saved.getConfigCode()));
        return F0Assembler.integrationConfig(saved);
    }

    // ---------- 内部 ----------
    private AssetApiKey requireKey(AssetContext ctx, String id) {
        AssetApiKey key = keyRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 凭据不存在"));
        if (!ctx.tenantId().equals(key.getTenantId())) {
            throw new ServiceException("[ASSET_002] 凭据不属于当前租户");
        }
        return key;
    }

    private IntegrationConfigVO maskConfig(IntegrationConfigVO vo) {
        if (vo != null && vo.getAuthConfig() != null && !vo.getAuthConfig().isBlank()) {
            vo.setAuthConfig("******");
        }
        return vo;
    }

    private LocalDateTime parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.length() == 10 ? value + "T23:59:59" : value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 过期时间格式错误：" + value);
        }
    }

    private Map<String, Object> keyFields(AssetApiKey key) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("accessKey", key.getAccessKey());
        fields.put("keyName", key.getKeyName());
        fields.put("status", key.getStatus());
        fields.put("scopes", key.getScopes());
        return fields;
    }
}
