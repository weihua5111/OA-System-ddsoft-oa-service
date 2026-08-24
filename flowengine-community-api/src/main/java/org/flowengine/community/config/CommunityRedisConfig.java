package org.flowengine.community.config;

import lombok.extern.slf4j.Slf4j;

/**
 * 社区模块 Redis 配置常量
 * <p>
 * 本类已迁移至 flowengine-community-infrastructure/config/
 * 请通过 @Import(FlowEngineCommunityInfrastructureAutoConfiguration.class) 引入配置
 *
 * @deprecated 已迁移至 flowengine-community-infrastructure 模块
 */
@Slf4j
@Deprecated
public class CommunityRedisConfig {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(CommunityRedisConfig.class);

    private CommunityRedisConfig() {}

    // ==================== 缓存区域 ====================

    public static final String CACHE_ARTICLE = "community:article:";
    public static final String CACHE_COMMENT = "community:comment:";
    public static final String CACHE_QUESTION = "community:question:";
    public static final String CACHE_ANSWER = "community:answer:";
    public static final String CACHE_VOTE = "community:vote:";
    public static final String CACHE_ACTIVITY = "community:activity:";
    public static final String CACHE_NOTICE = "community:notice:";
    public static final String CACHE_USER = "community:user:";
    public static final String CACHE_QUESTIONNAIRE = "community:questionnaire:";
    public static final String CACHE_TESTPAPER = "community:testpaper:";
    public static final String CACHE_EBOOK = "community:ebook:";
    public static final String CACHE_STATS = "community:stats:";
    public static final String CACHE_INTERACTION = "community:interaction:";

    // ==================== 缓存过期时间（秒） ====================

    public static final long CACHE_SHORT_TTL = 300;      // 5分钟
    public static final long CACHE_MEDIUM_TTL = 1800;    // 30分钟
    public static final long CACHE_LONG_TTL = 3600;     // 1小时
    public static final long CACHE_EXTRA_LONG_TTL = 86400; // 24小时

    static {
        LOG.warn("CommunityRedisConfig 已废弃，请迁移至 flowengine-community-infrastructure/config/");
    }
}
