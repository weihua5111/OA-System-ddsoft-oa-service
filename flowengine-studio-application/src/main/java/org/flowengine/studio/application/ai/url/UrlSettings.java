package org.flowengine.studio.application.ai.url;

import lombok.Data;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取与网页复刻配置化开关与安全参数。
 * <p>
 * 安全相关配置只能由运营方通过部署配置设定（application.yml/环境变量），不提供普通用户在线修改入口；
 * 内网域名白名单（{@code internal-allowlist}）默认空，仅管理员配置后生效（元数据/链路本地地址始终禁止）。
 */
@Data
@Component
public class UrlSettings {

    @Value("${flowengine.studio.ai.url.enabled:true}")
    private boolean enabled = true;

    /** 租户级关闭名单（逗号分隔）。 */
    @Value("${flowengine.studio.ai.url.disabled-tenants:}")
    private String disabledTenants = "";

    /** 域名白名单（逗号分隔，支持 example.com 或 *.example.com；空表示仅受 SSRF 规则约束）。 */
    @Value("${flowengine.studio.ai.url.allowed-domains:}")
    private String allowedDomains = "";

    /** 内网域名白名单（仅运营方管理员配置；默认空；元数据/链路本地地址始终禁止）。 */
    @Value("${flowengine.studio.ai.url.internal-allowlist:}")
    private String internalAllowlist = "";

    @Value("${flowengine.studio.ai.url.block-private-networks:true}")
    private boolean blockPrivateNetworks = true;

    @Value("${flowengine.studio.ai.url.allowed-ports:80,443}")
    private String allowedPorts = "80,443";

    @Value("${flowengine.studio.ai.url.max-redirects:5}")
    private int maxRedirects = 5;

    @Value("${flowengine.studio.ai.url.timeout-ms:30000}")
    private long timeoutMs = 30_000L;

    @Value("${flowengine.studio.ai.url.capture-process-timeout-ms:120000}")
    private long captureProcessTimeoutMs = 120_000L;

    @Value("${flowengine.studio.ai.url.max-response-bytes:10485760}")
    private long maxResponseBytes = 10L * 1024 * 1024;

    @Value("${flowengine.studio.ai.url.max-total-bytes:100663296}")
    private long maxTotalBytes = 96L * 1024 * 1024;

    @Value("${flowengine.studio.ai.url.max-subresource-requests:300}")
    private int maxSubresourceRequests = 300;

    @Value("${flowengine.studio.ai.url.max-concurrent-captures:2}")
    private int maxConcurrentCaptures = 2;

    // 20261227-chenweihua STOP-STUDIO-AI-22 R2：默认元素上限由 180 提升到 400（文档页 180 会截断首屏结构/表格单元格）
    @Value("${flowengine.studio.ai.url.max-elements:400}")
    private int maxElements = 400;

    @Value("${flowengine.studio.ai.url.robots-enabled:true}")
    private boolean robotsEnabled = true;

    @Value("${flowengine.studio.ai.url.user-agent:StudioAiUrlCapture/1.0 (+readonly; platform-configured)}")
    private String userAgent = "StudioAiUrlCapture/1.0 (+readonly; platform-configured)";

    @Value("${flowengine.studio.ai.url.locale:en-US}")
    private String locale = "en-US";

    @Value("${flowengine.studio.ai.url.settle-ms:700}")
    private long settleMs = 700L;

    @Value("${flowengine.studio.ai.url.network-idle-ms:12000}")
    private long networkIdleMs = 12_000L;

    @Value("${flowengine.studio.ai.url.capture-script:D:\\dev\\ddsoft-oa-web\\scripts\\studio\\url-capture.mjs}")
    private String captureScript = "D:\\dev\\ddsoft-oa-web\\scripts\\studio\\url-capture.mjs";

    @Value("${flowengine.studio.ai.url.node-command:node}")
    private String nodeCommand = "node";

    /** VLM 语义/图表补充（经 AI-07 网关 VISION 能力位）；不可用时真实降级为 DOM_ONLY。 */
    @Value("${flowengine.studio.ai.url.vlm-enrich-enabled:true}")
    private boolean vlmEnrichEnabled = true;

    @Value("${flowengine.studio.ai.url.vlm-max-tokens:2048}")
    private int vlmMaxTokens = 2048;

    /** 视觉 diff 迭代：≤3 轮硬夹（VisionDiffLoop 内部再夹），URL 阈值对齐 §3.1.1（SSIM 0.85）。 */
    @Value("${flowengine.studio.ai.url.diff-max-rounds:3}")
    private int diffMaxRounds = 3;

    @Value("${flowengine.studio.ai.url.diff-ssim-threshold:0.85}")
    private double diffSsimThreshold = 0.85d;

    @Value("${flowengine.studio.ai.url.diff-min-delta:0.002}")
    private double diffMinDelta = 0.002d;

    public Set<String> disabledTenantSet() {
        Set<String> out = new LinkedHashSet<>();
        if (disabledTenants == null || disabledTenants.isBlank()) {
            return out;
        }
        for (String part : disabledTenants.split(",")) {
            String v = part.trim();
            if (!v.isEmpty()) {
                out.add(v.toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    public boolean isTenantEnabled(String tenantId) {
        if (!enabled) {
            return false;
        }
        if (tenantId == null || tenantId.isBlank()) {
            return true;
        }
        return !disabledTenantSet().contains(tenantId.trim().toLowerCase(Locale.ROOT));
    }

    public List<String> allowedDomainList() {
        return splitCsv(allowedDomains);
    }

    public List<String> internalAllowlistEntries() {
        return splitCsv(internalAllowlist);
    }

    public Set<Integer> allowedPortSet() {
        Set<Integer> out = new LinkedHashSet<>();
        for (String part : splitCsv(allowedPorts)) {
            try {
                int port = Integer.parseInt(part);
                if (port > 0 && port <= 65535) {
                    out.add(port);
                }
            } catch (NumberFormatException ignored) {
                // 忽略非法配置项
            }
        }
        if (out.isEmpty()) {
            out.add(80);
            out.add(443);
        }
        return out;
    }

    public boolean isInternalAllowlistConfigured() {
        return !internalAllowlistEntries().isEmpty();
    }

    public int safeMaxElements() {
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：上限提升到 450（给根/区块容器节点留出 <500 maxNodes 余量）
        return Math.max(1, Math.min(maxElements, 450));
    }

    public int safeMaxConcurrentCaptures() {
        return Math.max(1, Math.min(maxConcurrentCaptures, 16));
    }

    /** 构造视觉 diff 使用的 VisionSettings 副本（不修改共享 Spring Bean）。 */
    public VisionSettings toVisionDiffSettings() {
        VisionSettings vision = new VisionSettings();
        vision.setDiffMaxRounds(Math.max(0, Math.min(3, diffMaxRounds)));
        vision.setDiffSsimThreshold(diffSsimThreshold > 0 ? diffSsimThreshold : 0.85d);
        vision.setDiffMinDelta(diffMinDelta > 0 ? diffMinDelta : 0.002d);
        return vision;
    }

    private static List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (String part : raw.split(",")) {
            String v = part.trim().toLowerCase(Locale.ROOT);
            if (!v.isEmpty()) {
                out.add(v);
            }
        }
        return out;
    }
}
