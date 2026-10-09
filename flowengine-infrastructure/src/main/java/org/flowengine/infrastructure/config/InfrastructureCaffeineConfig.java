package org.flowengine.infrastructure.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Infrastructure层Caffeine本地缓存配置
 * <p>
 * 高性能限制，（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：菜单缓存、租户缓存、部门缓存等基础数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.infrastructure.cache.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增，L1 Caffeine本地缓存实现
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */@AutoConfiguration

@Deprecated
public class InfrastructureCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 菜单多级缓存 */
    public static final String CACHE_MENU_MULTI = "infrastructure:menu:multi";

    /** 菜单缓存 */
    public static final String CACHE_MENU = "infrastructure:menu:info";

    /** 部门缓存 */
    public static final String CACHE_DEPT = "infrastructure:dept:info";

    /** 用户缓存 */
    public static final String CACHE_USER = "infrastructure:user:info";

    /** 角色缓存 */
    public static final String CACHE_ROLE = "infrastructure:role:info";

    /** 租户缓存 */
    public static final String CACHE_TENANT = "infrastructure:tenant:info";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 菜单多级本地缓存（L1）：
     * - 容量：10000条
     * - TTL：15分钟
     * - 适用：菜单多级缓存
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("infrastructureMenuMultiCache")
    public Cache<String, Object> infrastructureMenuMultiCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 菜单本地缓存（L1）：
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：菜单信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("infrastructureMenuCache")
    public Cache<String, Object> infrastructureMenuCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 部门本地缓存（L1）：
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：部门信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("infrastructureDeptCache")
    public Cache<String, Object> infrastructureDeptCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户本地缓存（L1）：
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：用户信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("infrastructureUserCache")
    public Cache<String, Object> infrastructureUserCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 角色本地缓存（L1）：
     * - 容量：2000条
     * - TTL：30分钟
     * - 适用：角色信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("infrastructureRoleCache")
    public Cache<String, Object> infrastructureRoleCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    // ==================== Domain 层迁移的缓存 Bean（20260408） ====================

    /** 租户信息缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_TENANT = "domain:tenant:info";

    /** 部门聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_DEPT = "domain:dept:root";

    /** 用户聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_USER = "domain:user:root";

    /** 角色聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_ROLE = "domain:role:root";

    /** 菜单聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_MENU = "domain:menu:root";

    /** IM关注聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_IM_ATTENTION = "domain:im:attention";

    /** IM团队聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_IM_GROUP = "domain:im:group";

    /** IM消息聚合根缓存（Domain层迁移） */
    public static final String CACHE_DOMAIN_IM_MESSAGE = "domain:im:message";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 租户本地缓存（L1）：
     * - 容量：1000条
     * - TTL：30分钟
     * - 适用：租户信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("infrastructureTenantCache")
    public Cache<String, Object> infrastructureTenantCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    // ==================== Domain 层迁移的缓存 Bean（20260408） ====================

    /**
     * 租户信息本地缓存（L1）- 从Domain层迁移：
     * - 容量：1000条
     * - TTL：30分钟
     * - 适用：租户基本信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainTenantCache")
    public Cache<String, Object> domainTenantCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 部门聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：部门实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainDeptCache")
    public Cache<String, Object> domainDeptCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：用户实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainUserCache")
    public Cache<String, Object> domainUserCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 角色聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：2000条
     * - TTL：30分钟
     * - 适用：角色实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainRoleCache")
    public Cache<String, Object> domainRoleCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 菜单聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：菜单实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainMenuCache")
    public Cache<String, Object> domainMenuCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * IM关注聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：20000条
     * - TTL：10分钟
     * - 适用：关注关系
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainImAttentionCache")
    public Cache<String, Object> domainImAttentionCache() {
        return Caffeine.newBuilder()
                .maximumSize(20_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * IM团队聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：5000条
     * - TTL：10分钟
     * - 适用：群组实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainImGroupCache")
    public Cache<String, Object> domainImGroupCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * IM消息聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：50000条
     * - TTL：5分钟
     * - 适用：消息实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainImMessageCache")
    public Cache<String, Object> domainImMessageCache() {
        return Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * IM会话聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：会话实体
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainImSessionCache")
    public Cache<String, Object> domainImSessionCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * IM系统消息聚合根本地缓存（L1）- 从Domain层迁移：
     * - 容量：20000条
     * - TTL：10分钟
     * - 适用：系统消息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("domainImSysMessageCache")
    public Cache<String, Object> domainImSysMessageCache() {
        return Caffeine.newBuilder()
                .maximumSize(20_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    // ==================== CQRS 读模型专用缓存 Bean（20260409）====================

    /**
     * 用户读模型本地缓存（L1）- CQRS专用：
     * - 容量：5000条（读模型比聚合根轻量）
     * - TTL：5分钟（读模型更新频繁，需较短TTL）
     * - 适用：用户 ReadModel 查询
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("cqrsUserReadModelCache")
    public Cache<String, Object> cqrsUserReadModelCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 角色读模型本地缓存（L1）- CQRS专用：
     * - 容量：1000条
     * - TTL：10分钟
     * - 适用：角色 ReadModel 查询
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("cqrsRoleReadModelCache")
    public Cache<String, Object> cqrsRoleReadModelCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 部门读模型本地缓存（L1）- CQRS专用：
     * - 容量：3000条
     * - TTL：10分钟
     * - 适用：部门 ReadModel 查询（树形数据较大）
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("cqrsDeptReadModelCache")
    public Cache<String, Object> cqrsDeptReadModelCache() {
        return Caffeine.newBuilder()
                .maximumSize(3_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    // ==================== API 层迁移的缓存 Bean（20260412） ====================
    // 迁移自 flowengine-api/org.flowengine.api.config.ApiCaffeineConfig

    /** OA菜单缓存 */
    public static final String CACHE_API_OA_MENU = "api:oa:menu";

    /** OA菜单类型缓存 */
    public static final String CACHE_API_OA_MENU_TYPE = "api:oa:menu:type";

    /** OA菜单验证缓存 */
    public static final String CACHE_API_OA_MENU_VERIFY = "api:oa:menu:verify";

    /** 系统扩展缓存 */
    public static final String CACHE_API_SYS_EXTEND = "api:sys:extend";

    /**
     * OA菜单本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：OA菜单数据
     * - 迁移自 flowengine-api 模块
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("apiOaMenuCache")
    public Cache<String, Object> apiOaMenuCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * OA菜单类型本地缓存（L1）
     * - 容量：1000条
     * - TTL：30分钟
     * - 适用：OA菜单类型数据
     * - 迁移自 flowengine-api 模块
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("apiOaMenuTypeCache")
    public Cache<String, Object> apiOaMenuTypeCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * OA菜单验证本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：OA菜单验证数据
     * - 迁移自 flowengine-api 模块
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("apiOaMenuVerifyCache")
    public Cache<String, Object> apiOaMenuVerifyCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 系统扩展本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：系统扩展数据
     * - 迁移自 flowengine-api 模块
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("apiSysExtendCache")
    public Cache<String, Object> apiSysExtendCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
