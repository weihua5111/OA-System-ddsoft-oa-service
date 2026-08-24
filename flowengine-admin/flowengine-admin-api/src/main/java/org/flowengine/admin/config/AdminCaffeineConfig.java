package org.flowengine.admin.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Admin模块 Caffeine本地缓存配置
 * <p>
 * 高性能限制（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：用户信息、角色权限、部门数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.admin.cache.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增，L1 Caffeine本地缓存实现
 */
@AutoConfiguration
public class AdminCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 用户信息缓存 */
    public static final String CACHE_USER_INFO = "admin:user:info";

    /** 角色信息缓存 */
    public static final String CACHE_ROLE_INFO = "admin:role:info";

    /** 部门信息缓存 */
    public static final String CACHE_DEPT_INFO = "admin:dept:info";

    /** 菜单权限缓存 */
    public static final String CACHE_MENU_PERMISSION = "admin:menu:permission";

    /** 字典数据缓存 */
    public static final String CACHE_DICT_DATA = "admin:dict:data";

    /** 配置参数缓存 */
    public static final String CACHE_CONFIG_PARAM = "admin:config:param";

    /** 员工信息缓存 */
    public static final String CACHE_EMPLOYEE = "admin:employee:info";

    /** 薪资数据缓存 */
    public static final String CACHE_WAGE = "admin:wage:data";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 用户信息本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：频繁访问的用户信息
     */
    @Bean("adminUserInfoCache")
    public Cache<String, Object> adminUserInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 角色信息本地缓存（L1）
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：角色权限数据（变更不频繁）
     */
    @Bean("adminRoleInfoCache")
    public Cache<String, Object> adminRoleInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 部门信息本地缓存（L1）
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：组织架构数据（变更不频繁）
     */
    @Bean("adminDeptInfoCache")
    public Cache<String, Object> adminDeptInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 菜单权限本地缓存（L1）
     * - 容量：10000条
     * - TTL：15分钟
     * - 适用：用户菜单权限
     */
    @Bean("adminMenuPermissionCache")
    public Cache<String, Object> adminMenuPermissionCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 字典数据本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：系统字典项
     */
    @Bean("adminDictDataCache")
    public Cache<String, Object> adminDictDataCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 配置参数本地缓存（L1）
     * - 容量：2000条
     * - TTL：30分钟
     * - 适用：系统配置参数
     */
    @Bean("adminConfigParamCache")
    public Cache<String, Object> adminConfigParamCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 员工信息本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：员工基础信息
     */
    @Bean("adminEmployeeCache")
    public Cache<String, Object> adminEmployeeCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 薪资数据本地缓存（L1）
     * - 容量：5000条
     * - TTL：5分钟
     * - 适用：工资条数据
     */
    @Bean("adminWageCache")
    public Cache<String, Object> adminWageCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 业务配置本地缓存（L1）
     * - 容量：2000条
     * - TTL：30分钟
     * - 适用：业务特殊配置
     */
    @Bean("adminBusinessConfigCache")
    public Cache<String, Object> adminBusinessConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 应用配置本地缓存（L1）
     * - 容量：3000条
     * - TTL：15分钟
     * - 适用：应用页面配置
     */
    @Bean("adminAppConfigCache")
    public Cache<String, Object> adminAppConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(3_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
