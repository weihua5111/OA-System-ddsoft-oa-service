package org.flowengine.application.im.service.impl;

import com.alibaba.fastjson2.JSONObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImVideoMessageService;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.GroupRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * P1-3 视频消息：格式白名单 + 大小限制后落盘到统一 IM 附件目录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImVideoMessageServiceImpl implements ImVideoMessageService {

    private static final Set<String> VIDEO_EXTENSIONS = Set.of(
            "mp4", "webm", "ogg", "ogv", "mov", "m4v", "avi", "mkv"
    );
    /** 与前端 SendBox 一致：100MB */
    private static final long MAX_BYTES = 100L * 1024 * 1024;

    private final ImMessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final ImSecurityUtil securityUtil;

    @Override
    public JSONObject uploadVideo(MultipartFile file) {
        FileSecurityValidator.ValidationResult validationResult = FileSecurityValidator.validate(file);
        if (!validationResult.isValid()) {
            throw new IllegalArgumentException("文件上传失败: " + validationResult.getMessage());
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("文件为空");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("视频大小不能超过 100MB");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "video.mp4";
        String suffix = "";
        int dot = originalName.lastIndexOf('.');
        if (dot > 0) {
            suffix = originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        if (suffix.isEmpty()) {
            String contentType = file.getContentType();
            if (contentType != null) {
                String ct = contentType.toLowerCase(Locale.ROOT);
                if (ct.contains("mp4")) suffix = "mp4";
                else if (ct.contains("webm")) suffix = "webm";
                else if (ct.contains("quicktime")) suffix = "mov";
                else if (ct.contains("ogg")) suffix = "ogv";
            }
            if (suffix.isEmpty()) {
                suffix = "mp4";
            }
        }
        if (!VIDEO_EXTENSIONS.contains(suffix)) {
            throw new IllegalArgumentException("不支持的视频格式: " + suffix + "，允许: " + VIDEO_EXTENSIONS);
        }

        String basePath = FileStorageUtils.getBasePath();
        if (basePath == null || basePath.isBlank()) {
            throw new IllegalStateException("文件存储根目录未初始化");
        }
        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        Path dir = Paths.get(basePath, "im", dateDir);
        try {
            Files.createDirectories(dir);
            String savedName = UUID.randomUUID().toString().replace("-", "")
                    + "_" + System.nanoTime()
                    + "." + suffix;
            Path dest = dir.resolve(savedName);
            file.transferTo(dest.toFile());

            String url = "/im/" + dateDir + "/" + savedName;
            JSONObject result = new JSONObject();
            result.put("url", url);
            result.put("name", originalName);
            result.put("size", file.getSize());
            log.info("[Video] 上传成功: url={}, size={}", url, file.getSize());
            return result;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Video] 上传失败: {}", e.getMessage(), e);
            throw new IllegalStateException("视频上传失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<String> getVideoUrl(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return Optional.empty();
        }
        Optional<ImMessage> opt = messageRepository.findById(msgId.trim());
        if (opt.isEmpty()) {
            return Optional.empty();
        }
        ImMessage m = opt.get();
        assertCanAccess(m);
        Integer ct = m.getContentType();
        if (ct == null || ct != 4) {
            return Optional.empty();
        }
        String url = m.getFileUrl();
        if (url == null || url.isBlank()) {
            url = m.getContent();
        }
        if (url == null || url.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(url.trim());
    }

    /**
     * 媒体访问归属校验：单聊需为发送方或接收方；群聊需为群成员，否则拒绝。
     */
    private void assertCanAccess(ImMessage message) {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        String uid = String.valueOf(userId);
        boolean allowed = uid.equals(message.getFromUserId()) || uid.equals(message.getToUserId());
        if (!allowed && ("group".equals(message.getType())
                || (message.getChatType() != null && message.getChatType() == 1))) {
            String groupId = message.getToGroupId() != null ? message.getToGroupId() : message.getToUserId();
            allowed = groupId != null && groupRepository.isMember(groupId, uid);
        }
        if (!allowed) {
            throw new IllegalArgumentException("无权访问该媒体");
        }
    }
}
