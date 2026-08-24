package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.StrUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 20260405-OnlyOffice 工具类
 * 处理 JWT Token 生成和验证
 */
@Slf4j
@Service
public class OnlyOfficeUtil {
    
    private final OnlyOfficeProperties properties;

    public OnlyOfficeUtil(OnlyOfficeProperties properties) {
        this.properties = properties;
    }

    /**
     * 编辑器页面路径
     */
    public static final String OFFICE_EDIT_PAGE = "onlyoffice/editor";

    /**
     * 创建 JWT Token
     */
    public String createToken(Map<String, Object> payloadClaims) {
        if (!properties.isEnabled() || StrUtil.isBlank(properties.getJwtSecret())) {
            return null;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            Date now = new Date();
            Date expiry = new Date(now.getTime() + properties.getTokenExpireSeconds() * 1000);

            return Jwts.builder()
                    .claims(payloadClaims)
                    .issuedAt(now)
                    .expiration(expiry)
                    .signWith(key)
                    .compact();
        } catch (Exception e) {
            log.error("JWT Token创建失败", e);
            return null;
        }
    }

    /**
     * 验证 JWT Token
     */
    public boolean verifyToken(String token) {
        if (StrUtil.isBlank(token) || StrUtil.isBlank(properties.getJwtSecret())) {
            return false;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            log.warn("JWT Token验证失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 解析 JWT Token
     */
    public Map<String, Object> parseToken(String token) {
        if (StrUtil.isBlank(token) || StrUtil.isBlank(properties.getJwtSecret())) {
            return null;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            var claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new HashMap<>(claims);
        } catch (Exception e) {
            log.warn("JWT Token解析失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 是否启用 Token
     */
    public boolean isTokenEnabled() {
        return properties.isEnabled() && StrUtil.isNotBlank(properties.getJwtSecret());
    }

    /**
     * 获取回调URL
     */
    public String buildCallbackUrl(String documentKey, String fileId, String fileName, String fileType) {
        StringBuilder url = new StringBuilder(properties.getCallbackUrl());
        if (url.indexOf("?") == -1) {
            url.append("?");
        } else {
            url.append("&");
        }
        url.append("key=").append(documentKey);
        url.append("&fileId=").append(fileId);
        if (StrUtil.isNotBlank(fileName)) {
            url.append("&fileName=").append(fileName);
        }
        if (StrUtil.isNotBlank(fileType)) {
            url.append("&fileType=").append(fileType);
        }
        return url.toString();
    }
}
