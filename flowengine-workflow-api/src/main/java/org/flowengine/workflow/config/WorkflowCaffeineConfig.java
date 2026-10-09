package org.flowengine.workflow.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Workflow模块 Caffeine本地缓存配置
 * <p>
 * 高性能限制（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：流程定义、流程实例、任务数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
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
 */@Configuration

@Deprecated
public class WorkflowCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 流程定义缓存 */
    public static final String CACHE_PROCESS_DEFINITION = "workflow:process:definition";

    /** 流程实例缓存 */
    public static final String CACHE_PROCESS_INSTANCE = "workflow:process:instance";

    /** 任务数据缓存 */
    public static final String CACHE_TASK_DATA = "workflow:task:data";

    /** 待办列表缓存 */
    public static final String CACHE_TODO_LIST = "workflow:task:todo";

    /** 已办列表缓存 */
    public static final String CACHE_DONE_LIST = "workflow:task:done";

    /** 抄送记录缓存*/
    public static final String CACHE_CC_LIST = "workflow:task:cc";

    /** 表单数据缓存 */
    public static final String CACHE_FORM_DATA = "workflow:form:data";

    /** 流程配置缓存 */
    public static final String CACHE_FLOW_CONFIG = "workflow:config";

    /** 台账数据缓存 */
    public static final String CACHE_LEDGER_DATA = "workflow:ledger:data";

    /** 节点设置缓存 */
    public static final String CACHE_STEP_SETTING = "workflow:step:setting";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 流程定义本地缓存（L1）
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：流程定义信息（变更不频繁）
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowProcessDefinitionCache")
    public Cache<String, Object> workflowProcessDefinitionCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 流程实例本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：流程实例信息
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowProcessInstanceCache")
    public Cache<String, Object> workflowProcessInstanceCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 任务数据本地缓存（L1）
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：待办、已办、待签任务
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowTaskDataCache")
    public Cache<String, Object> workflowTaskDataCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 待办列表本地缓存（L1）
     * - 容量：50000条
     * - TTL：2分钟
     * - 适用：用户待办任务列表
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowTodoListCache")
    public Cache<String, Object> workflowTodoListCache() {
        return Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 已办列表本地缓存（L1）
     * - 容量：50000条
     * - TTL：5分钟
     * - 适用：用户已办任务列表
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowDoneListCache")
    public Cache<String, Object> workflowDoneListCache() {
        return Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 抄送记录本地缓存（L1）
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：抄送任务列表
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowCCListCache")
    public Cache<String, Object> workflowCCListCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 表单数据本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：表单数据（含附件等大对象）
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowFormDataCache")
    public Cache<String, Object> workflowFormDataCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 流程配置本地缓存（L1）
     * - 容量：2000条
     * - TTL：30分钟
     * - 适用：流程启动配置
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowFlowConfigCache")
    public Cache<String, Object> workflowFlowConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 台账数据本地缓存（L1）
     * - 容量：50000条
     * - TTL：5分钟
     * - 适用：台账表单数据
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowLedgerDataCache")
    public Cache<String, Object> workflowLedgerDataCache() {
        return Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 节点设置本地缓存（L1）
     * - 容量：5000条
     * - TTL：30分钟
     * - 适用：流程节点配置
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowStepSettingCache")
    public Cache<String, Object> workflowStepSettingCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 笔记标签本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：便签标签
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowNoteLabelCache")
    public Cache<String, Object> workflowNoteLabelCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 笔记数据本地缓存（L1）
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：便签内容
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("workflowNoteCache")
    public Cache<String, Object> workflowNoteCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
