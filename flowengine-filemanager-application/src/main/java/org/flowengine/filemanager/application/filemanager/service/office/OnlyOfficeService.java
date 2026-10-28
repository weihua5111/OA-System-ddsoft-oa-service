package org.flowengine.filemanager.application.filemanager.service.office;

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
    /** 20261026-chenweihua：会话 → 编辑者用户ID 映射（回调侧用来记录操作人） */
    private static final String PREFIX_EDITOR_USER = "filemanager:onlyoffice:editor:";

    /**
     * 获取文件编辑锁状态
     *
     * <p>20261025-chenweihua：返回值从固定的 "1" 改为锁持有者串（{@code userId:userName}），
     * 让上层能告诉用户「谁正在编辑」而不只是「有人在编辑」。</p>
     */
    public Object getFileEditSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_LOCK + fileId);
        return bucket.get();
    }

    /**
     * 添加文件编辑锁，并记录持有者。
     *
     * <p>20261025-chenweihua：原实现只写死 "1"，只知道「有人在编辑」不知道是谁，
     * 前端无法给出「张三正在编辑，请稍后」这类提示。改为写入 {@code userId:userName}。</p>
     *
     * @param fileId   文件 ID
     * @param userId   持有者用户 ID
     * @param userName 持有者用户名（展示用，允许为空）
     */
    public void addFileEditSign(Long fileId, String userId, String userName) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_LOCK + fileId);
        bucket.set(buildLockHolder(userId, userName), properties.getEditLockExpireSeconds(), TimeUnit.SECONDS);
        log.info("文件编辑锁添加成功: fileId={}, holder={}", fileId, userId);
    }

    /**
     * 20261025-chenweihua：续期编辑锁，不改动持有者。
     *
     * <p>DS 在文档处于编辑中时会周期性地回调 status=1，这属于心跳而非「有人新开了文档」。
     * 若心跳也走 {@link #addFileEditSign} 就会把持有者冲掉，
     * 于是前端提示的编辑者会在真正编辑的人与 DS 心跳之间反复横跳。</p>
     */
    public void refreshFileEditSign(Long fileId) {
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_FILE_LOCK + fileId);
        String holder = bucket.get();
        if (holder == null) {
            // 心跳先于 open 到达（理论上不该发生），此时没有持有者可续，补一个占位持有者
            bucket.set(buildLockHolder("unknown", ""), properties.getEditLockExpireSeconds(), TimeUnit.SECONDS);
            return;
        }
        bucket.set(holder, properties.getEditLockExpireSeconds(), TimeUnit.SECONDS);
    }

    /**
     * 20261025-chenweihua：拼装锁持有者串。
     *
     * <p>用 {@code userId:userName} 而不是 JSON：这份值只用于展示编辑者，
     * 不参与任何鉴权判定，结构越简单越不容易出解析歧义。
     * 用户名里的冒号会被替换掉，避免解析时把用户名截断。</p>
     */
    private String buildLockHolder(String userId, String userName) {
        String safeId = userId == null ? "unknown" : userId;
        String safeName = userName == null ? "" : userName.replace(':', ' ');
        return safeId + ":" + safeName;
    }

    /**
     * 20261025-chenweihua：取编辑锁持有者的用户 ID，用于「是不是我自己」的判断。
     */
    public String getFileEditLockHolderUserId(Long fileId) {
        Object holder = getFileEditSign(fileId);
        if (holder == null) {
            return null;
        }
        String text = holder.toString();
        int idx = text.indexOf(':');
        return idx > 0 ? text.substring(0, idx) : text;
    }

    /**
     * 20261025-chenweihua：取编辑锁持有者的展示名。
     */
    public String getFileEditLockHolderName(Long fileId) {
        Object holder = getFileEditSign(fileId);
        if (holder == null) {
            return null;
        }
        String text = holder.toString();
        int idx = text.indexOf(':');
        return idx >= 0 ? text.substring(idx + 1) : "";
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
     * 20261026-chenweihua：记录本次编辑会话的发起人（用户ID）。
     *
     * <p><b>为什么需要</b>：DS 的回调是<b>服务器到服务器</b>的请求，浏览器那头的登录态
     * 不在这条链路上 ⇒ 回调处理器拿不到「是谁改的」。
     * 而版本号更新要写 {@code fe_file_manager.update_by}，若只能写死一个字符串，
     * 文件的「最后修改人」就永远是假的。</p>
     *
     * <p><b>为什么用文档Key而不是fileId做键</b>：同一文件可能被多人先后打开，
     * 每次打开都是一个独立会话（documentKey 里的 versionNum 不同），
     * 按 documentKey 存才能保证「这次回调属于哪次打开」。</p>
     *
     * <p>过期时间与文件URL映射一致（tokenExpireSeconds），会话结束回调会清掉。</p>
     *
     * @param documentKey 文档会话Key
     * @param userId      编辑者用户ID
     */
    public void addFileEditorUser(String documentKey, String userId) {
        if (StrUtil.isBlank(documentKey) || StrUtil.isBlank(userId)) {
            return;
        }
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_EDITOR_USER + documentKey);
        bucket.set(userId, properties.getTokenExpireSeconds(), TimeUnit.SECONDS);
    }

    /**
     * 20261026-chenweihua：取本次编辑会话的发起人（用户ID）。
     *
     * @param documentKey 文档会话Key
     * @return 编辑者用户ID；取不到时返回 null（调用方决定兜底值）
     */
    public String getFileEditorUser(String documentKey) {
        if (StrUtil.isBlank(documentKey)) {
            return null;
        }
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_EDITOR_USER + documentKey);
        return bucket.get();
    }

    /**
     * 20261026-chenweihua：删除会话的编辑者记录（会话结束时清理）。
     */
    public void delFileEditorUser(String documentKey) {
        if (StrUtil.isBlank(documentKey)) {
            return;
        }
        RBucket<String> bucket = redissonClient.getBucket(PREFIX_EDITOR_USER + documentKey);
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
     *
     * <p>20261025-chenweihua：改为<b>稳定 key</b>，不再每次 open 都换新的。</p>
     *
     * <p><b>为什么这是必须改的</b>：DS 用 {@code document.key} 判定「是不是同一个编辑会话」。
     * key 每次都变的话，DS 会给每个打开者各建一份独立会话 —— 表现为两个后果：</p>
     * <ol>
     *   <li>协同彻底失效：两人同时打开，看到的彼此不是同一份实时内容；</li>
     *   <li>后保存的直接覆盖先保存的：两份会话各自持有一份内存态，
     *       保存时都写回同一个文件，落盘的是最后那一份，前一个人的修改凭空消失。</li>
     * </ol>
     * 官方口径一致：同一文档要用同一个 key，多个用户才会连到同一会话。</p>
     *
     * <p><b>为什么 key 里带版本号</b>：文件内容变了（版本号 +1）时 key 随之改变，
     * DS 判定为「文档已更新」并重新拉取最新文件；
     * 内容没变时 key 不变，DS 复用已缓存的会话，不会白跑一次转换。</p>
     *
     * <p>组成：{@code fileId_版本号_模式}。模式前缀区分 edit / view，
     * 两者是不同会话，不能共用一个 key。</p>
     */
    public String generateDocumentKey(Long fileId, Integer versionNum, String prefix) {
        return fileId + "_" + (versionNum == null ? 0 : versionNum) + "_" + prefix;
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
