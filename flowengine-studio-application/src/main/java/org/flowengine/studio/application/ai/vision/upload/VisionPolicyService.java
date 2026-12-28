package org.flowengine.studio.application.ai.vision.upload;

import lombok.RequiredArgsConstructor;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21：上传前告知 + 租户级外发开关（Q15 默认 A）。
 * 开关配置化：全局 enabled + disabled-tenants（可由部署/环境变量按租户关闭）。
 */
@Service
@RequiredArgsConstructor
public class VisionPolicyService {

    private final VisionSettings settings;

    public Map<String, Object> config(String tenantId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("enabled", settings.isTenantEnabled(tenantId));
        out.put("globalEnabled", settings.isEnabled());
        out.put("tenantId", tenantId);
        out.put("noticeRequired", true);
        out.put("noticeText", settings.getNoticeText());
        out.put("providerDescription", settings.getProviderDescription());
        out.put("allowedFormats", new java.util.ArrayList<>(VisionConstants.ALLOWED_FORMATS));
        out.put("rejectedFormats", java.util.List.of("SVG"));
        out.put("maxBytes", VisionConstants.MAX_BYTES);
        out.put("maxPixels", VisionConstants.MAX_PIXELS);
        out.put("maxDimension", VisionConstants.MAX_DIMENSION);
        out.put("viewports", VisionConstants.VIEWPORT_WIDTHS);
        out.put("metadataStripping", true);
        out.put("exifStripping", true);
        out.put("managedAsset", true);
        out.put("ocrMode", "paddleocr/easyocr 优先（可插拔），不可用时降级为 VLM 文本抽取并记录");
        out.put("omniparser", "可选增强，默认关闭");
        return out;
    }

    public void requireTenantEnabled(String tenantId) {
        if (!settings.isTenantEnabled(tenantId)) {
            throw new VisionException(VisionConstants.ERR_TENANT_DISABLED,
                    "当前租户已关闭图片外发视觉识别（Q15 租户级开关）");
        }
    }

    public void requireNoticeAcknowledged(Boolean acknowledged) {
        if (!Boolean.TRUE.equals(acknowledged)) {
            throw new VisionException(VisionConstants.ERR_NOTICE_REQUIRED,
                    "上传前需确认已阅读告知：图片将送平台配置的视觉模型识别");
        }
    }
}
