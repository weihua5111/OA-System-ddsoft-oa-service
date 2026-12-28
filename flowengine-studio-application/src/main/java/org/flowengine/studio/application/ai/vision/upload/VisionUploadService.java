package org.flowengine.studio.application.ai.vision.upload;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.flowengine.studio.domain.ai.vision.StudioVisionAssetRepository;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP1：图片上传/粘贴受控登记服务。
 * <p>
 * 安全链路：告知确认 → 租户开关 → 大小 → SVG/魔数校验 → 像素/解压上限 → 病毒扫描 →
 * EXIF/元数据剥离 → 剥离后再校验 → 受管存储 → 资产登记（租户/所有者隔离）。
 * 日志与请求摘要不保存原图 base64 / 原始字节。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VisionUploadService {

    private final VisionPolicyService policyService;
    private final StudioVisionAssetRepository assetRepository;
    private final VisionAssetStorage storage;
    private final VirusScanPort virusScanPort;
    private final VisionSettings settings;

    public record UploadCommand(
            String tenantId,
            Long userId,
            boolean admin,
            Long projectId,
            String fileName,
            byte[] bytes,
            Boolean noticeAcknowledged
    ) {
    }

    public record UploadOutcome(StudioVisionAsset asset, Map<String, Object> view, Map<String, Object> requestSummary) {
    }

    public UploadOutcome upload(UploadCommand command) {
        if (command == null || command.bytes() == null || command.bytes().length == 0) {
            throw new VisionException(VisionConstants.ERR_EMPTY_FILE, "上传图片为空");
        }
        String tenantId = normalizeTenant(command.tenantId());
        if (command.userId() == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "缺少当前用户身份");
        }
        // 1) 上传前告知确认 + 租户级开关
        policyService.requireTenantEnabled(tenantId);
        policyService.requireNoticeAcknowledged(command.noticeAcknowledged());
        // 2) 大小校验（先于解析）
        if (command.bytes().length > VisionConstants.MAX_BYTES) {
            throw new VisionException(VisionConstants.ERR_TOO_LARGE,
                    "图片超过大小上限 " + (VisionConstants.MAX_BYTES / 1024 / 1024) + "MB");
        }
        // 3) SVG/XML 拒绝 + 魔数/像素/解压上限
        VisionImageInspector.ImageInfo info = VisionImageInspector.inspect(command.bytes());
        // 4) 病毒/恶意内容扫描（原图）
        VirusScanPort.ScanResult scan = virusScanPort.scan(command.bytes(), info.type().mimeType());
        if (scan == null || !scan.clean()) {
            throw new VisionException(VisionConstants.ERR_VIRUS_DETECTED,
                    "图片未通过安全扫描: " + (scan == null ? "无结果" : Objects.toString(scan.detail(), "可疑内容")));
        }
        // 5) EXIF/元数据剥离
        VisionMetadataStripper.StripResult stripped = VisionMetadataStripper.strip(command.bytes(), info.type());
        byte[] clean = stripped.bytes();
        if (clean == null || clean.length == 0) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "元数据剥离后图片为空");
        }
        // 6) 剥离后再次校验（尺寸/像素不变，防止剥离破坏容器结构）
        VisionImageInspector.ImageInfo recheck = VisionImageInspector.inspect(clean);
        if (recheck.type() != info.type() || recheck.width() != info.width() || recheck.height() != info.height()) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "元数据剥离后图片校验不一致");
        }
        verifyDecodable(clean, info.type(), info.width(), info.height());
        // 7) 内容寻址 + 同租户去重
        String sha256 = sha256Hex(clean);
        StudioVisionAsset existing = assetRepository.selectBySha256(tenantId, sha256);
        if (existing != null) {
            log.info("[StudioAiVision][upload] dedupe tenantId={} assetId={} format={} sha256={}...",
                    tenantId, existing.getId(), existing.getFormat(), sha256.substring(0, 12));
            return new UploadOutcome(existing, toView(existing), summary(existing, true));
        }
        String storageRef = storage.store(tenantId, sha256, info.type().extension(), clean);
        String safeName = sanitizeName(command.fileName(), info.type());
        LocalDateTime now = LocalDateTime.now();
        String owner = String.valueOf(command.userId());
        StudioVisionAsset asset = new StudioVisionAsset()
                .setTenantId(tenantId)
                .setProjectId(command.projectId())
                .setOwnerId(owner)
                .setAssetName(safeName)
                .setFormat(info.type().name())
                .setMimeType(info.type().mimeType())
                .setFileSize((long) clean.length)
                .setWidth(info.width())
                .setHeight(info.height())
                .setSha256(sha256)
                .setStorageRef(storageRef)
                .setExifStripped(true)
                .setMetadataStripped(true)
                .setVirusScanStatus("CLEAN")
                .setStatus("ACTIVE")
                .setCreateBy(owner)
                .setCreateTime(now)
                .setUpdateBy(owner)
                .setUpdateTime(now)
                .setDelFlag("0");
        assetRepository.insert(asset);
        log.info("[StudioAiVision][upload] tenantId={} userId={} assetId={} format={} {}x{} bytes={} exifStripped={} metadataStripped={} scan={}",
                tenantId, owner, asset.getId(), asset.getFormat(), asset.getWidth(), asset.getHeight(),
                asset.getFileSize(), asset.getExifStripped(), asset.getMetadataStripped(), scan.scanner());
        return new UploadOutcome(asset, toView(asset), summary(asset, false));
    }

    /** 按租户读取受管资产（跨租户按不存在处理，避免泄露存在性）。 */
    public StudioVisionAsset requireAsset(String tenantId, Long assetId) {
        String tenant = normalizeTenant(tenantId);
        if (assetId == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "assetId 不能为空");
        }
        StudioVisionAsset asset = assetRepository.selectByIdAndTenant(assetId, tenant);
        if (asset == null) {
            throw new VisionException(VisionConstants.ERR_ASSET_NOT_FOUND, "参考图资产不存在或无权访问");
        }
        return asset;
    }

    public byte[] loadBytes(StudioVisionAsset asset) {
        if (asset == null) {
            throw new VisionException(VisionConstants.ERR_ASSET_NOT_FOUND, "参考图资产不存在");
        }
        return storage.load(asset.getStorageRef());
    }

    public Map<String, Object> toView(StudioVisionAsset asset) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("assetId", asset.getId() == null ? null : String.valueOf(asset.getId()));
        view.put("projectId", asset.getProjectId() == null ? null : String.valueOf(asset.getProjectId()));
        view.put("assetName", asset.getAssetName());
        view.put("format", asset.getFormat());
        view.put("mimeType", asset.getMimeType());
        view.put("fileSize", asset.getFileSize());
        view.put("width", asset.getWidth());
        view.put("height", asset.getHeight());
        view.put("sha256", asset.getSha256());
        view.put("exifStripped", asset.getExifStripped());
        view.put("metadataStripped", asset.getMetadataStripped());
        view.put("virusScanStatus", asset.getVirusScanStatus());
        view.put("status", asset.getStatus());
        view.put("ownerId", asset.getOwnerId());
        view.put("createTime", asset.getCreateTime() == null ? null : asset.getCreateTime().toString());
        // 注意：不返回 storageRef 以外路径细节，不返回任何原图 base64/原始字节
        return view;
    }

    /** 请求摘要：只含资产元信息与摘要值，不含原图 base64 与原始字节。 */
    public Map<String, Object> summary(StudioVisionAsset asset, boolean reused) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("assetId", asset.getId() == null ? null : String.valueOf(asset.getId()));
        summary.put("assetFormat", asset.getFormat());
        summary.put("assetWidth", asset.getWidth());
        summary.put("assetHeight", asset.getHeight());
        summary.put("assetBytes", asset.getFileSize());
        summary.put("assetSha256", asset.getSha256());
        summary.put("exifStripped", asset.getExifStripped());
        summary.put("metadataStripped", asset.getMetadataStripped());
        summary.put("virusScanStatus", asset.getVirusScanStatus());
        summary.put("reused", reused);
        return summary;
    }

    private static void verifyDecodable(byte[] bytes, VisionImageType type, int width, int height) {
        if (type == VisionImageType.WEBP) {
            // JDK ImageIO 无内置 WebP 解码器；WebP 已在文件头解析阶段校验尺寸/编码块
            return;
        }
        try {
            ImageIO.setUseCache(false);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() != width || image.getHeight() != height) {
                throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "图片解码失败或尺寸与文件头不一致");
            }
        } catch (VisionException e) {
            throw e;
        } catch (Exception e) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "图片解码失败: " + e.getMessage());
        }
    }

    private static String sanitizeName(String fileName, VisionImageType type) {
        String base = fileName == null ? "" : fileName.trim();
        base = base.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        base = base.replaceAll("[\\r\\n\\t\\u0000-\\u001f]", "").trim();
        if (base.isEmpty()) {
            base = "vision-upload." + type.extension();
        }
        if (base.length() > 255) {
            base = base.substring(0, 255);
        }
        return base;
    }

    private static String normalizeTenant(String tenantId) {
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId.trim().toLowerCase(Locale.ROOT);
    }

    static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            throw new VisionException(VisionConstants.ERR_INTERNAL, "SHA-256 计算失败", e);
        }
    }
}
