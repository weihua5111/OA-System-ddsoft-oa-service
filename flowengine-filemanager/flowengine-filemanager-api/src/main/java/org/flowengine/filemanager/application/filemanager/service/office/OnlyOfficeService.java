package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 20260405-OnlyOffice 服务类
 * 处理文件编辑锁、缓存管理等
 */
@Slf4j
@Service
public class OnlyOfficeService {
    
    private final OnlyOfficeProperties properties;
    private final RedissonClient redissonClient;

    public OnlyOfficeService(OnlyOfficeProperties properties, RedissonClient redissonClient) {
        this.properties = properties;
        this.redissonClient = redissonClient;
    }

    /**
     * 缓存前缀常量
     */
    private static final String PREFIX_FILE_LOCK = "filemanager:onlyoffice:lock:edit:";
    private static final String PREFIX_FILE_URL = "filemanager:onlyoffice:url:";
    private static final String PREFIX_FILE_KEY = "filemanager:onlyoffice:key:";
    private static final String PREFIX_TEMP_FILE = "filemanager:onlyoffice:temp:";
    private static final String PREFIX_UPLOAD_LOCK = "filemanager:onlyoffice:lock:upload:";

    /**
     * 获取文件编辑锁状态
     */
    public Object getFileEditSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_LOCK + fileId);
        return bucket.get();
    }

    /**
     * 添加文件编辑锁
     */
    public void addFileEditSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_LOCK + fileId);
        bucket.set("1", properties.getEditLockExpireSeconds(), TimeUnit.SECONDS);
        log.info("文件编辑锁添加成功: fileId={}", fileId);
    }

    /**
     * 删除文件编辑锁
     */
    public void delFileEditSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_LOCK + fileId);
        bucket.delete();
        log.info("文件编辑锁删除成功: fileId={}", fileId);
    }

    /**
     * 获取文件上传锁状态
     */
    public Object getFileUploadSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_UPLOAD_LOCK + fileId);
        return bucket.get();
    }

    /**
     * 添加文件上传锁
     */
    public void addFileUploadSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_UPLOAD_LOCK + fileId);
        bucket.set("1", properties.getEditLockExpireSeconds(), TimeUnit.SECONDS);
    }

    /**
     * 删除文件上传锁
     */
    public void delFileUploadSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_UPLOAD_LOCK + fileId);
        bucket.delete();
    }

    /**
     * 获取文件Key
     */
    public Object getFileKey(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_KEY + fileId);
        return bucket.get();
    }

    /**
     * 添加文件Key映射
     */
    public void addFileKey(Long fileId, String documentKey) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_KEY + fileId);
        bucket.set(documentKey, properties.getTokenExpireSeconds(), TimeUnit.SECONDS);
    }

    /**
     * 删除文件Key映射
     */
    public void delFileKey(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_KEY + fileId);
        bucket.delete();
    }

    /**
     * 获取文件URL
     */
    public Object getFileUrl(String documentKey) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_URL + documentKey);
        return bucket.get();
    }

    /**
     * 添加文件URL映射
     */
    public void addFileUrl(String documentKey, String fileUrl) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_URL + documentKey);
        bucket.set(fileUrl, properties.getTokenExpireSeconds(), TimeUnit.SECONDS);
        log.debug("文件URL缓存添加: key={}, url={}", documentKey, fileUrl);
    }

    /**
     * 删除文件URL映射
     */
    public void delFileUrl(String documentKey) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_URL + documentKey);
        bucket.delete();
    }

    /**
     * 获取临时文件URL
     */
    public Object getTempFileUrl(String documentKey) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_TEMP_FILE + documentKey);
        return bucket.get();
    }

    /**
     * 添加临时文件URL
     */
    public void addTempFileUrl(String documentKey, String fileUrl) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_TEMP_FILE + documentKey);
        bucket.set(fileUrl, properties.getTokenExpireSeconds(), TimeUnit.SECONDS);
    }

    /**
     * 删除临时文件URL
     */
    public void delTempFileUrl(String documentKey) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_TEMP_FILE + documentKey);
        bucket.delete();
    }

    /**
     * 生成唯一的文档Key
     */
    public String generateDocumentKey(Long fileId, Integer versionNum, String prefix) {
        return IdUtil.fastSimpleUUID() + "_" + fileId + "_" + versionNum + "_" + prefix;
    }

    /**
     * 检查文件是否正在被编辑
     */
    public boolean isFileEditing(Long fileId) {
        return getFileEditSign(fileId) != null;
    }

    /**
     * 检查文件是否正在被上传
     */
    public boolean isFileUploading(Long fileId) {
        return getFileUploadSign(fileId) != null;
    }

    /**
     * 创建JWT Token
     * @param claims Token claims
     * @return JWT token string
     */
    public String createJwtToken(Map<String, Object> claims) {
        if (StrUtil.isBlank(properties.getJwtSecret())) {
            return null;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            long now = System.currentTimeMillis();
            long expireSeconds = properties.getTokenExpireSeconds();

            return Jwts.builder()
                    .claims(claims)
                    .issuedAt(new Date(now))
                    .expiration(new Date(now + expireSeconds * 1000L))
                    .signWith(key)
                    .compact();
        } catch (Exception e) {
            log.error("创建JWT Token失败", e);
            return null;
        }
    }
}
