package org.flowengine.filemanager.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * FileManager模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：文件记录、权限、库配置等
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.filemanager.cache.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@AutoConfiguration
public class FilemanagerCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 文件记录缓存 */
    public static final String CACHE_FILE_RECORD = "filemanager:file:record";

    /** 文件权限缓存 */
    public static final String CACHE_FILE_AUTH = "filemanager:file:auth";

    /** 文件分享缓存 */
    public static final String CACHE_FILE_SHARE = "filemanager:file:share";

    /** 库配置缓存 */
    public static final String CACHE_LIBRARY_CONFIG = "filemanager:library:config";

    /** 异步任务缓存 */
    public static final String CACHE_ASYNC_TASK = "filemanager:async:task";

    /** 文件操作日志缓存 */
    public static final String CACHE_FILE_LOG = "filemanager:file:log";

    /** 分片上传缓存 */
    public static final String CACHE_SLICE_UPLOAD = "filemanager:slice:upload";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 文件记录本地缓存（L1）
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：文件记录信息
     */
    @Bean("filemanagerFileRecordCache")
    public Cache<String, Object> filemanagerFileRecordCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 文件权限本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：文件权限信息
     */
    @Bean("filemanagerFileAuthCache")
    public Cache<String, Object> filemanagerFileAuthCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 文件分享本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：文件分享信息
     */
    @Bean("filemanagerFileShareCache")
    public Cache<String, Object> filemanagerFileShareCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 库配置本地缓存（L1）
     * - 容量：100条
     * - TTL：30分钟
     * - 适用：文件库配置信息
     */
    @Bean("filemanagerLibraryConfigCache")
    public Cache<String, Object> filemanagerLibraryConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 异步任务本地缓存（L1）
     * - 容量：2000条
     * - TTL：2分钟
     * - 适用：异步任务状态
     */
    @Bean("filemanagerAsyncTaskCache")
    public Cache<String, Object> filemanagerAsyncTaskCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 文件操作日志本地缓存（L1）
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：文件操作日志
     */
    @Bean("filemanagerFileLogCache")
    public Cache<String, Object> filemanagerFileLogCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 分片上传本地缓存（L1）
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：分片上传状态
     */
    @Bean("filemanagerSliceUploadCache")
    public Cache<String, Object> filemanagerSliceUploadCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
