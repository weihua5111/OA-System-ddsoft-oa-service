package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.run.StudioAiVisionApplicationService;
import org.flowengine.studio.application.ai.vision.run.VisionRunCommand;
import org.flowengine.studio.application.ai.vision.run.VisionRunResult;
import org.flowengine.studio.application.ai.vision.upload.VisionPolicyService;
import org.flowengine.studio.application.ai.vision.upload.VisionUploadService;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21：图片复刻 REST 接口（视觉配置/上传/资产查询/复刻运行/run 查询）。
 * <p>
 * 端点：
 * <ul>
 *   <li>{@code GET /studio/ai/vision/config}：租户级开关、上传前告知文案、上限与视口配置；</li>
 *   <li>{@code POST /studio/ai/vision/upload}（multipart）与 {@code POST /studio/ai/vision/upload/paste}（JSON base64）：
 *       受控资产登记（PNG/JPG/WebP ≤10MB、魔数/病毒/EXIF 剥离/像素上限/租户隔离），需 noticeAcknowledged=true；</li>
 *   <li>{@code GET /studio/ai/vision/assets/{assetId}}：本租户受管资产元信息；</li>
 *   <li>{@code POST /studio/ai/vision/clone}：按受管资产运行视觉复刻管线；</li>
 *   <li>{@code GET /studio/ai/vision/runs/{runId}}：run 记录摘要（只读）。</li>
 * </ul>
 * 不新增 Action 契约/分发（Action Gateway 分发实现不在既定独占文件域），上传按 §6.6 受控资产登记接口处理；
 * 产出 SIR/UI Document；传入 pageId 时仅新增标准草稿（不直接改页面/版本，应用/回滚走 Action Mesh HITL）。
 * 错误码由 {@link StudioAiVisionExceptionHandler} 统一映射。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/ai/vision")
@SaCheckLogin
public class StudioAiVisionController {

    private final VisionPolicyService policyService;
    private final VisionUploadService uploadService;
    private final StudioAiVisionApplicationService visionApplicationService;

    @GetMapping("/config")
    public R<Map<String, Object>> config() {
        return R.ok(policyService.config(currentTenant()));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                         @RequestParam(value = "noticeAcknowledged", required = false)
                                         Boolean noticeAcknowledged,
                                         @RequestParam(value = "projectId", required = false) String projectId)
            throws IOException {
        if (file == null || file.isEmpty()) {
            throw new VisionException(VisionConstants.ERR_EMPTY_FILE, "上传图片为空");
        }
        byte[] bytes = file.getBytes();
        VisionUploadService.UploadOutcome outcome = uploadService.upload(new VisionUploadService.UploadCommand(
                currentTenant(),
                currentUserId(),
                isAdminQuietly(),
                parseOptionalLong(projectId, "projectId"),
                file.getOriginalFilename(),
                bytes,
                noticeAcknowledged));
        return R.ok(toUploadResponse(outcome));
    }

    @PostMapping(value = "/upload/paste", consumes = MediaType.APPLICATION_JSON_VALUE)
    public R<Map<String, Object>> paste(@RequestBody PasteRequest body) {
        if (body == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "请求体不能为空");
        }
        byte[] bytes = decodeBase64Image(body.getImageBase64());
        VisionUploadService.UploadOutcome outcome = uploadService.upload(new VisionUploadService.UploadCommand(
                currentTenant(),
                currentUserId(),
                isAdminQuietly(),
                parseOptionalLong(body.getProjectId(), "projectId"),
                body.getFileName() == null || body.getFileName().isBlank() ? "pasted-image.png" : body.getFileName(),
                bytes,
                body.getNoticeAcknowledged()));
        return R.ok(toUploadResponse(outcome));
    }

    @GetMapping("/assets/{assetId}")
    public R<Map<String, Object>> asset(@PathVariable("assetId") String assetId) {
        StudioVisionAsset asset = uploadService.requireAsset(currentTenant(),
                parseOptionalLong(assetId, "assetId"));
        return R.ok(uploadService.toView(asset));
    }

    @PostMapping(value = "/clone", consumes = MediaType.APPLICATION_JSON_VALUE)
    public R<Map<String, Object>> cloneImage(@RequestBody CloneRequest body) {
        if (body == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "请求体不能为空");
        }
        Long assetId = parseOptionalLong(body.getAssetId(), "assetId");
        VisionRunCommand command = new VisionRunCommand(
                currentTenant(),
                currentUserId(),
                isAdminQuietly(),
                parseOptionalLong(body.getProjectId(), "projectId"),
                parseOptionalLong(body.getPageId(), "pageId"),
                assetId,
                body.getInstruction(),
                body.getGenerateDraftPreview() == null || body.getGenerateDraftPreview(),
                body.getMultiViewport() == null || body.getMultiViewport(),
                null,
                body.getSessionId(),
                body.getWorkaiRunId());
        VisionRunResult result = visionApplicationService.run(command);
        return R.ok(toCloneResponse(result));
    }

    /**
     * 20261228-chenweihua STUDIO-AI-21 OI-1：clone 响应在 run 摘要之外带回 SIR 文档（区块级审阅）、
     * UI Document、落库草稿 id 与并排预览可重复 token；previewToken 仅出现在响应体，不写入 run 摘要。
     */
    private static Map<String, Object> toCloneResponse(VisionRunResult result) {
        Map<String, Object> out = new LinkedHashMap<>(result.toMap());
        if (result.sir() != null) {
            out.put("sir", result.sir());
        }
        if (result.compiledDocument() != null) {
            out.put("document", result.compiledDocument());
        }
        if (result.draftId() != null && !result.draftId().isBlank()) {
            out.put("draftId", result.draftId());
        }
        if (result.previewToken() != null && !result.previewToken().isBlank()) {
            out.put("previewToken", result.previewToken());
        }
        if (result.draftError() != null && !result.draftError().isBlank()) {
            out.put("draftError", result.draftError());
        }
        return out;
    }

    @GetMapping("/runs/{runId}")
    public R<Map<String, Object>> run(@PathVariable("runId") String runId) {
        return R.ok(visionApplicationService.getRunOwned(currentTenant(), currentUserId(), isAdminQuietly(), runId));
    }

    private static Map<String, Object> toUploadResponse(VisionUploadService.UploadOutcome outcome) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("asset", outcome.view());
        out.put("requestSummary", outcome.requestSummary());
        return out;
    }

    private static byte[] decodeBase64Image(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new VisionException(VisionConstants.ERR_EMPTY_FILE, "粘贴图片为空");
        }
        String data = raw.trim();
        int comma = data.indexOf(',');
        if (data.startsWith("data:") && comma > 0) {
            data = data.substring(comma + 1);
        }
        data = data.replaceAll("\\s+", "");
        // 解码前先按 base64 长度粗判上限（4/3 膨胀），避免恶意超大数据占用内存
        long estimated = (long) data.length() * 3L / 4L;
        if (estimated > VisionConstants.MAX_BYTES + 1024L * 1024L) {
            throw new VisionException(VisionConstants.ERR_TOO_LARGE,
                    "图片超过大小上限 " + (VisionConstants.MAX_BYTES / 1024 / 1024) + "MB");
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(data);
            if (bytes.length > VisionConstants.MAX_BYTES) {
                throw new VisionException(VisionConstants.ERR_TOO_LARGE,
                        "图片超过大小上限 " + (VisionConstants.MAX_BYTES / 1024 / 1024) + "MB");
            }
            return bytes;
        } catch (IllegalArgumentException e) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "imageBase64 不是合法的 base64 数据");
        }
    }

    private static Long parseOptionalLong(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (Exception e) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, field + " 格式不正确");
        }
    }

    private static Long currentUserId() {
        try {
            return Long.valueOf(LoginHelper.getUserIdStr());
        } catch (Exception e) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "当前用户身份无效");
        }
    }

    private static String currentTenant() {
        String tenantId = TenantHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }

    public static class PasteRequest {
        private String imageBase64;
        private String fileName;
        private Boolean noticeAcknowledged;
        private String projectId;

        public String getImageBase64() {
            return imageBase64;
        }

        public void setImageBase64(String imageBase64) {
            this.imageBase64 = imageBase64;
        }

        public String getFileName() {
            return fileName;
        }

        public void setFileName(String fileName) {
            this.fileName = fileName;
        }

        public Boolean getNoticeAcknowledged() {
            return noticeAcknowledged;
        }

        public void setNoticeAcknowledged(Boolean noticeAcknowledged) {
            this.noticeAcknowledged = noticeAcknowledged;
        }

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }
    }

    public static class CloneRequest {
        private String assetId;
        private String instruction;
        private String projectId;
        private String pageId;
        private Boolean generateDraftPreview;
        private Boolean multiViewport;
        private String sessionId;
        private String workaiRunId;

        public String getAssetId() {
            return assetId;
        }

        public void setAssetId(String assetId) {
            this.assetId = assetId;
        }

        public String getInstruction() {
            return instruction;
        }

        public void setInstruction(String instruction) {
            this.instruction = instruction;
        }

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        public String getPageId() {
            return pageId;
        }

        public void setPageId(String pageId) {
            this.pageId = pageId;
        }

        public Boolean getGenerateDraftPreview() {
            return generateDraftPreview;
        }

        public void setGenerateDraftPreview(Boolean generateDraftPreview) {
            this.generateDraftPreview = generateDraftPreview;
        }

        public Boolean getMultiViewport() {
            return multiViewport;
        }

        public void setMultiViewport(Boolean multiViewport) {
            this.multiViewport = multiViewport;
        }

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public String getWorkaiRunId() {
            return workaiRunId;
        }

        public void setWorkaiRunId(String workaiRunId) {
            this.workaiRunId = workaiRunId;
        }
    }
}
