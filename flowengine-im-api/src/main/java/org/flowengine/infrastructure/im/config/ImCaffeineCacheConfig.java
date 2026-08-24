package org.flowengine.infrastructure.im.config;

/**
 * IM缓存常量配置
 * <p>
 * 定义IM模块使用的Caffeine缓存名称常量，供各Service引用。
 */
public class ImCaffeineCacheConfig {
    public static final String CACHE_GROUP_INFO = "groupInfo";
    public static final String CACHE_SESSION = "session";
    public static final String CACHE_MESSAGE = "message";
    public static final String CACHE_SEARCH_SUGGEST = "searchSuggest";
    public static final String CACHE_HOTSPOT = "hotspot";
}
