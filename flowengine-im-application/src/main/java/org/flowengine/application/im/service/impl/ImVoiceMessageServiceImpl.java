package org.flowengine.application.im.service.impl;

import com.alibaba.fastjson2.JSONObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImVoiceMessageService;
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
 * P1-2 语音消息：校验格式后落盘到统一 IM 附件目录；转写暂未接入 ASR。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImVoiceMessageServiceImpl implements ImVoiceMessageService {

    private static final Set<String> VOICE_EXTENSIONS = Set.of(
            "webm", "mp3", "wav", "amr", "ogg", "m4a", "aac", "opus"
    );

    private final ImMessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final ImSecurityUtil securityUtil;

    @Override
    public JSONObject uploadVoice(MultipartFile file) {
        FileSecurityValidator.ValidationResult validationResult = FileSecurityValidator.validate(file);
        if (!validationResult.isValid()) {
            throw new IllegalArgumentException("文件上传失败: " + validationResult.getMessage());
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("文件为空");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "voice.webm";
        String suffix = "";
        int dot = originalName.lastIndexOf('.');
        if (dot > 0) {
            suffix = originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        if (suffix.isEmpty()) {
            String contentType = file.getContentType();
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("webm")) {
                suffix = "webm";
            } else if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("mpeg")) {
                suffix = "mp3";
            } else {
                suffix = "webm";
            }
        }
        if (!VOICE_EXTENSIONS.contains(suffix)) {
            throw new IllegalArgumentException("不支持的语音格式: " + suffix + "，允许: " + VOICE_EXTENSIONS);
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
            result.put("name", originalName.startsWith("voice_") ? originalName : "voice_" + System.currentTimeMillis() + "." + suffix);
            result.put("size", file.getSize());
            log.info("[Voice] 上传成功: url={}, size={}", url, file.getSize());
            return result;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Voice] 上传失败: {}", e.getMessage(), e);
            throw new IllegalStateException("语音上传失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<String> getVoiceUrl(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return Optional.empty();
        }
        return messageRepository.findById(msgId.trim())
                .map(m -> {
                    assertCanAccess(m);
                    return m;
                })
                .map(this::resolveVoiceUrl)
                .filter(u -> u != null && !u.isBlank());
    }

    @Override
    public Optional<String> transcribe(String msgId, MultipartFile file) {
        // ASR 未接入：保留接口，调用方按 empty 处理
        log.debug("[Voice] transcribe 未开通: msgId={}, hasFile={}", msgId, file != null && !file.isEmpty());
        return Optional.empty();
    }

    private String resolveVoiceUrl(ImMessage message) {
        if (message == null) {
            return null;
        }
        Integer ct = message.getContentType();
        if (ct == null || ct != 3) {
            // 非 VOICE 也可返回 fileUrl（转发/容错）
        }
        if (message.getFileUrl() != null && !message.getFileUrl().isBlank()) {
            return normalize(message.getFileUrl());
        }
        String content = message.getContent();
        if (content != null && !content.isBlank() && !content.matches("\\d{1,4}(\\.\\d+)?")) {
            return normalize(content);
        }
        return null;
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

    private static String normalize(String value) {
        String v = value.trim();
        if (v.startsWith("/api/")) {
            v = v.substring(4);
        }
        if (!v.startsWith("/") && !v.startsWith("http")) {
            v = "/" + v;
        }
        return v;
    }
}
