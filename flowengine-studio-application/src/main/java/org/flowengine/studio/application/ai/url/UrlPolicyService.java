package org.flowengine.studio.application.ai.url;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取策略配置视图与租户开关（配置值来自部署配置，无在线写接口）。
 * <p>
 * 内网域名白名单仅运营方管理员通过部署配置项 {@code flowengine.studio.ai.url.internal-allowlist} 设定（默认空），
 * 普通用户请求体无法指定内网；接口仅返回是否已配置，不回显内网主机名清单。
 */
@Service
@RequiredArgsConstructor
public class UrlPolicyService {

    private final UrlSettings settings;

    public Map<String, Object> config(String tenantId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("enabled", settings.isTenantEnabled(tenantId));
        out.put("globalEnabled", settings.isEnabled());
        out.put("tenantId", tenantId);
        out.put("allowedSchemes", new ArrayList<>(UrlConstants.ALLOWED_SCHEMES));
        out.put("blockPrivateNetworks", settings.isBlockPrivateNetworks());
        out.put("internalAllowlistConfigured", settings.isInternalAllowlistConfigured());
        out.put("internalAllowlistNote", "内网域名白名单仅运营方管理员通过部署配置设定，普通用户不可指定内网地址");
        out.put("domainAllowlistConfigured", !settings.allowedDomainList().isEmpty());
        out.put("allowedPorts", new ArrayList<>(settings.allowedPortSet()));
        out.put("maxRedirects", settings.getMaxRedirects());
        out.put("timeoutMs", settings.getTimeoutMs());
        out.put("maxResponseBytes", settings.getMaxResponseBytes());
        out.put("maxTotalBytes", settings.getMaxTotalBytes());
        out.put("maxSubresourceRequests", settings.getMaxSubresourceRequests());
        out.put("maxConcurrentCaptures", settings.safeMaxConcurrentCaptures());
        out.put("robotsRespected", settings.isRobotsEnabled());
        out.put("readOnly", true);
        out.put("methodsAllowed", List.of("GET"));
        out.put("noCredentialFill", true);
        out.put("noExternalHotlink", true);
        out.put("externalAssetPolicy", UrlConstants.EXTERNAL_ASSET_PLACEHOLDER);
        out.put("modes", List.of(UrlConstants.MODE_DOM_PLUS_VLM, UrlConstants.MODE_DOM_ONLY));
        out.put("vlmEnrichEnabled", settings.isVlmEnrichEnabled());
        out.put("viewports", new ArrayList<>(UrlConstants.VIEWPORTS));
        out.put("diffMaxRounds", Math.max(0, Math.min(3, settings.getDiffMaxRounds())));
        out.put("noticeText", "仅抓取公开或已授权的 http/https 页面；服务端以只读 GET 渲染并遵守 robots.txt，不代填凭据、不提交表单；"
                + "可用时会将截图发送至平台配置的视觉模型（VISION 能力位）补充页面语义与图表，不可用时自动降级为纯 DOM 模式并如实标注；"
                + "外部图片/图标以占位替换，不热链外网。");
        out.put("loginHint", "目标页面需要登录时返回 URL_AUTH_REQUIRED，不代填凭据，请改用上传截图方式");
        return out;
    }

    public void requireTenantEnabled(String tenantId) {
        if (!settings.isTenantEnabled(tenantId)) {
            throw new UrlException(UrlConstants.ERR_TENANT_DISABLED, "当前租户已关闭 URL 抓取与网页复刻");
        }
    }
}
