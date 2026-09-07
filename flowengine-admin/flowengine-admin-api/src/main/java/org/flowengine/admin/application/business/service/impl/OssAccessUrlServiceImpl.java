package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.OssAccessUrlService;
import org.flowengine.admin.application.vo.OssAccessUrlVO;
import org.flowengine.admin.domain.model.business.entity.OssAccessUrl;
import org.flowengine.admin.infrastructure.business.mapper.OssAccessUrlMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 文件访问 URL 服务实现
 * 
 * <p>设计要点：
 * <ul>
 *   <li>永久 URL：直接返回 /resource/{fileId}，不写库。</li>
 *   <li>临时 URL：使用 SHA-1(fileId|expiredTime|SECRET) 签名，
 *       写入 sys_oss_access_url 便于审计，并返回 /resource/{fileId}?token=...&exp=...</li>
 * </ul>
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 安全加固：OSS密钥改为从配置注入
 * 原因：防止敏感凭据硬编码在代码中
 * 使用方式：通过配置项 oss.access-secret 注入
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OssAccessUrlServiceImpl implements OssAccessUrlService {

    /** 与 OSS 网关共享的对称密钥，通过配置注入。 */
    @Value("${oss.access-secret}")
    private String secret;

    /** 临时 URL 默认有效期（秒）。 */
    private static final int DEFAULT_TTL = 600;

    private final OssAccessUrlMapper mapper;

    @Override
    public OssAccessUrlVO get(Long fileId, String accessType, Integer ttlSeconds) {
        OssAccessUrlVO vo = new OssAccessUrlVO();
        vo.setAccessType(accessType);
        if (OssAccessUrl.TYPE_PERMANENT.equalsIgnoreCase(accessType)) {
            vo.setUrl(buildPermanentUrl(fileId));
            return vo;
        }
        // 临时
        int ttl = ttlSeconds == null || ttlSeconds <= 0 ? DEFAULT_TTL : ttlSeconds;
        LocalDateTime expired = LocalDateTime.now().plusSeconds(ttl);
        String token = sha1(fileId + "|" + expired + "|" + secret);
        vo.setUrl(buildTemporaryUrl(fileId, token, expired));
        vo.setExpiredTime(expired);
        // 审计
        OssAccessUrl record = new OssAccessUrl()
                .setFileId(fileId)
                .setAccessType(OssAccessUrl.TYPE_TEMPORARY)
                .setAccessUrl(vo.getUrl())
                .setExpiredTime(expired);
        saveQuietly(record);
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    void saveQuietly(OssAccessUrl record) {
        try {
            mapper.insert(record);
        } catch (Exception e) {
            log.warn("记录临时访问 URL 失败，fileId={}", record.getFileId(), e);
        }
    }

    private String buildPermanentUrl(Long fileId) {
        return "/resource/" + fileId;
    }

    private String buildTemporaryUrl(Long fileId, String token, LocalDateTime expired) {
        return "/resource/" + fileId
                + "?token=" + token
                + "&exp=" + expired.toString().replace("T", " ");
    }

    /** JDK 自带 SHA-1，避免引入 hutool 等三方依赖。 */
    private static String sha1(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-1 在所有合规 JDK 中必存在
            throw new IllegalStateException("SHA-1 不可用", e);
        }
    }
}