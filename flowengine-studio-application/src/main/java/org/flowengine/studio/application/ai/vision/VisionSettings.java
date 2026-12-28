package org.flowengine.studio.application.ai.vision;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-21：视觉管线配置化开关与参数。
 * <p>
 * Q15 默认 A：全局默认允许外发视觉识别（上传前必须告知并确认），租户级开关通过
 * {@code flowengine.studio.ai.vision.disabled-tenants}（逗号分隔租户ID）关闭；
 * 管理员通过部署配置关闭，不新增绕过 Action Mesh 的在线写接口。
 */
@Data
@Component
public class VisionSettings {

    @Value("${flowengine.studio.ai.vision.enabled:true}")
    private boolean enabled = true;

    /** 租户级关闭名单（逗号分隔）。 */
    @Value("${flowengine.studio.ai.vision.disabled-tenants:}")
    private String disabledTenants = "";

    @Value("${flowengine.studio.ai.vision.notice-text:上传的图片将发送至平台配置的视觉模型端点进行识别（用于生成页面结构），请勿上传含敏感个人信息的截图；服务端会先剥离 EXIF 等元数据再受管存储。}")
    private String noticeText = "上传的图片将发送至平台配置的视觉模型端点进行识别（用于生成页面结构），请勿上传含敏感个人信息的截图；服务端会先剥离 EXIF 等元数据再受管存储。";

    @Value("${flowengine.studio.ai.vision.provider-description:平台 ModelGateway VISION 能力位（主选 deepseek-v4.1-flash-1214；主选不可用时由网关按已激活端点路由）}")
    private String providerDescription = "平台 ModelGateway VISION 能力位（主选 deepseek-v4.1-flash-1214；主选不可用时由网关按已激活端点路由）";

    @Value("${flowengine.studio.ai.vision.storage-dir:}")
    private String storageDir = "";

    @Value("${flowengine.studio.ai.vision.chunk-height:900}")
    private int chunkHeight = 900;

    @Value("${flowengine.studio.ai.vision.chunk-min-height:260}")
    private int chunkMinHeight = 260;

    @Value("${flowengine.studio.ai.vision.vlm-max-tokens:8192}")
    private int vlmMaxTokens = 8192;

    @Value("${flowengine.studio.ai.vision.vlm-timeout-ms:150000}")
    private long vlmTimeoutMs = 150_000L;

    /**
     * 20261227-chenweihua：文本补漏第二遍 VLM 调用开关（OCR 不可用时加强全部可见文本召回；
     * 调用次数与 token 计入感知元信息/run usage，不伪造文本）。
     */
    @Value("${flowengine.studio.ai.vision.text-audit-enabled:true}")
    private boolean textAuditEnabled = true;

    /** 可选的 PaddleOCR/EasyOCR 命令行（输出 JSON 数组）；为空时如实降级为 VLM 文本抽取。 */
    @Value("${flowengine.studio.ai.vision.ocr-command:}")
    private String ocrCommand = "";

    @Value("${flowengine.studio.ai.vision.ocr-timeout-ms:30000}")
    private long ocrTimeoutMs = 30_000L;

    /** 可选 OmniParser 增强（默认关闭，非首期硬依赖）。 */
    @Value("${flowengine.studio.ai.vision.omniparser-enabled:false}")
    private boolean omniParserEnabled = false;

    @Value("${flowengine.studio.ai.vision.preview-base-url:http://127.0.0.1:${server.port:8083}}")
    private String previewBaseUrl = "http://127.0.0.1:8083";

    @Value("${flowengine.studio.ai.vision.preview-token-ttl-ms:60000}")
    private long previewTokenTtlMs = 60_000L;

    /**
     * 20261228-chenweihua STUDIO-AI-21 OI-1：人工审阅并排对比使用的可重复预览 token TTL（默认 10 分钟）。
     * 仅影响 clone 响应返回的 UI 预览链接，不影响渲染器一次性 token。
     */
    @Value("${flowengine.studio.ai.vision.ui-preview-token-ttl-ms:600000}")
    private long uiPreviewTokenTtlMs = 600_000L;

    @Value("${flowengine.studio.ai.vision.playwright-script:D:\\dev\\ddsoft-oa-web\\scripts\\studio\\render-draft-preview.mjs}")
    private String playwrightScript = "D:\\dev\\ddsoft-oa-web\\scripts\\studio\\render-draft-preview.mjs";

    @Value("${flowengine.studio.ai.vision.node-command:node}")
    private String nodeCommand = "node";

    @Value("${flowengine.studio.ai.vision.render-timeout-ms:45000}")
    private long renderTimeoutMs = 45_000L;

    @Value("${flowengine.studio.ai.vision.render-java-fallback:true}")
    private boolean renderJavaFallback = true;

    @Value("${flowengine.studio.ai.vision.diff-max-rounds:3}")
    private int diffMaxRounds = 3;

    @Value("${flowengine.studio.ai.vision.diff-ssim-threshold:0.80}")
    private double diffSsimThreshold = 0.80d;

    @Value("${flowengine.studio.ai.vision.diff-min-delta:0.002}")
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

    public String resolvedStorageDir() {
        if (storageDir != null && !storageDir.isBlank()) {
            return storageDir.trim();
        }
        return System.getProperty("java.io.tmpdir", ".") + "/flowengine-studio-vision-assets";
    }
}
