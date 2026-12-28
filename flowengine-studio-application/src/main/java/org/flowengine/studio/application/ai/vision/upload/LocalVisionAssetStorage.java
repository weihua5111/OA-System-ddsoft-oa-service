package org.flowengine.studio.application.ai.vision.upload;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 20261227-chenweihua STUDIO-AI-21：本地受管存储实现（按 tenant/sha256 内容寻址）。
 * 配置项 flowengine.studio.ai.vision.storage-dir；测试可指向临时目录。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LocalVisionAssetStorage implements VisionAssetStorage {

    private final VisionSettings settings;

    @Override
    public String store(String tenantId, String sha256, String extension, byte[] bytes) {
        String safeTenant = sanitize(tenantId);
        String safeSha = sanitize(sha256);
        String safeExt = sanitize(extension);
        if (safeSha.length() < 8 || safeExt.isEmpty()) {
            throw new VisionException(VisionConstants.ERR_INTERNAL, "受管资产存储参数非法");
        }
        String ref = safeTenant + "/" + safeSha + "." + safeExt;
        Path target = Paths.get(settings.resolvedStorageDir()).resolve(ref).normalize();
        try {
            Files.createDirectories(target.getParent());
            Path tmp = Files.createTempFile(target.getParent(), "asset-", ".tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return ref;
        } catch (IOException e) {
            throw new VisionException(VisionConstants.ERR_INTERNAL, "受管资产存储失败: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] load(String storageRef) {
        if (storageRef == null || storageRef.isBlank()) {
            throw new VisionException(VisionConstants.ERR_ASSET_NOT_FOUND, "受管资产存储引用为空");
        }
        Path path = Paths.get(settings.resolvedStorageDir()).resolve(storageRef).normalize();
        if (!path.startsWith(Paths.get(settings.resolvedStorageDir()).toAbsolutePath().normalize())) {
            throw new VisionException(VisionConstants.ERR_FORBIDDEN, "非法受管资产存储引用");
        }
        try {
            byte[] bytes = Files.readAllBytes(path);
            if (bytes.length > VisionConstants.MAX_BYTES) {
                throw new VisionException(VisionConstants.ERR_TOO_LARGE, "受管资产超过大小上限");
            }
            return bytes;
        } catch (IOException e) {
            throw new VisionException(VisionConstants.ERR_ASSET_NOT_FOUND, "受管资产读取失败");
        }
    }

    private static String sanitize(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("[^A-Za-z0-9_-]", "");
    }
}
